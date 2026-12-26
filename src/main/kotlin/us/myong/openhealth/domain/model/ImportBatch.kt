package us.myong.openhealth.domain.model

import kotlin.reflect.KClass

public typealias ImportBatchId = Id<ImportBatch>

public enum class ImportDecision { NEW, UPDATED, UNCHANGED, REVIEW_REQUIRED }

/** Patient scope is part of the identity of clinical resources, including imaging. */
public data class SourceRecordKey(
    public val provider: Namespace,
    public val type: KClass<*>,
    public val externalId: String,
    public val patientId: PatientId? = null,
    public val channel: MeasurementChannel? = null,
) {
    init {
        require(externalId.isNotBlank())
        require(channel == null || (requiresPatient && patientId != null))
    }

    public val requiresPatient: Boolean
        get() = type !in directoryTypes
}

private val directoryTypes =
    setOf(
        Patient::class,
        Organization::class,
        Practitioner::class,
        PractitionerRole::class,
        Medication::class,
        Location::class,
        HealthcareService::class,
        CodeSystem::class,
        ValueSet::class,
        ConceptMap::class,
    )

public data class ImportItem(
    public val key: SourceRecordKey,
    public val fingerprint: String,
    public val decision: ImportDecision,
    public val measurement: MeasurementSource? = null,
) {
    init {
        require(fingerprint.isNotBlank())
        require(decision == ImportDecision.REVIEW_REQUIRED || key.requiresPatient == (key.patientId != null))
        if (measurement != null) {
            val channel = requireNotNull(key.channel)
            require(measurement.key(channel.metric, key.type, channel.system) == key)
        }
    }
}

public data class ImportCounts(
    public val created: Int,
    public val updated: Int,
    public val unchanged: Int,
    public val review: Int,
) {
    init {
        require(minOf(created, updated, unchanged, review) >= 0)
        require(created.toLong() + updated + unchanged + review <= Int.MAX_VALUE) { "Import total exceeds Int range" }
    }

    public val total: Int get() = created + updated + unchanged + review
}

/** Fingerprints identify source revisions. Conflicting duplicates in one delivery require review. */
public class ImportBatch(
    id: ImportBatchId = ImportBatchId(),
    public val provider: Namespace,
    public val source: Identifier,
    public val bundleId: BundleId? = null,
    public val collection: PersonalCollection? = null,
) : AggregateRoot<ImportBatch>(id) {
    init {
        if (collection != null) {
            require(id == collection.batchId && provider == collection.provider.namespace)
            require(source == Identifier(id.value, provider))
        }
    }

    public var isSealed: Boolean = false
        private set

    internal fun seal(run: PersonalCollection) {
        check(!isSealed && collection == run)
        isSealed = true
    }

    private val decisions = mutableListOf<ImportItem>()
    private val seen = mutableMapOf<SourceRecordKey, ImportItem>()
    private var totals = emptyCounts
    private val totalsByType = mutableMapOf<KClass<*>, ImportCounts>()
    public val items: ImmutableList<ImportItem> get() = ImmutableList(decisions)

    public fun classify(
        key: SourceRecordKey,
        fingerprint: String,
        existing: ImportItem? = null,
    ): ImportItem = classify(key, fingerprint, existing, null)

    public fun classifyMeasurement(
        source: MeasurementSource,
        metric: Code,
        fingerprint: String,
        existing: ImportItem? = null,
        type: KClass<*> = Observation::class,
    ): ImportItem = classify(source.key(metric, type), fingerprint, existing, source)

    public fun classify(
        record: HealthRecord,
        fingerprint: String,
        existing: ImportItem? = null,
    ): ImportItem = classify(record.sourceKey, fingerprint, existing, record.source)

    /** A caller must explicitly select a coding from a multi-coded observation. */
    public fun classify(
        observation: Observation,
        metric: Coding,
        fingerprint: String,
        existing: ImportItem? = null,
    ): ImportItem {
        val source = requireNotNull(observation.measurement)
        require(metric in observation.code.codings)
        return classify(source.key(metric.code, system = metric.system), fingerprint, existing, source)
    }

    /** Includes ECG-only and other single-instant deliveries. Never combines different patients. */
    public fun coverage(patientId: PatientId): MeasurementCoverage? {
        val samples = decisions.mapNotNull { it.measurement }.filter { it.patientId == patientId }
        if (samples.isEmpty()) return null
        val dates = samples.flatMap { listOf(it.localDate, (it.end ?: it.start).toLocalDate()) }
        return MeasurementCoverage(
            samples.minBy { it.start.toInstant() }.start,
            samples.maxBy { (it.end ?: it.start).toInstant() }.let { it.end ?: it.start },
            dates.min(),
            dates.max(),
        )
    }

    private fun classify(
        key: SourceRecordKey,
        fingerprint: String,
        existing: ImportItem?,
        measurement: MeasurementSource?,
    ): ImportItem {
        check(!isSealed)
        require(key.provider == provider && (existing == null || existing.key == key))
        if (collection != null) {
            require(key.requiresPatient && key.patientId == collection.subject.patientId)
            require(collection.provider.accepts(key)) { "Unexpected resource for this provider" }
        }
        val previous = seen[key]
        val decision =
            when {
                key.requiresPatient && key.patientId == null -> ImportDecision.REVIEW_REQUIRED
                !key.requiresPatient && key.patientId != null -> ImportDecision.REVIEW_REQUIRED
                previous?.decision == ImportDecision.REVIEW_REQUIRED -> ImportDecision.REVIEW_REQUIRED
                existing?.decision == ImportDecision.REVIEW_REQUIRED -> ImportDecision.REVIEW_REQUIRED
                previous != null && previous.fingerprint != fingerprint -> ImportDecision.REVIEW_REQUIRED
                previous != null -> ImportDecision.UNCHANGED
                existing == null -> ImportDecision.NEW
                existing.fingerprint == fingerprint -> ImportDecision.UNCHANGED
                key.channel?.identifiedBySource == false -> ImportDecision.REVIEW_REQUIRED
                else -> ImportDecision.UPDATED
            }
        val item = ImportItem(key, fingerprint, decision, measurement)
        totals = totals.increment(decision)
        totalsByType[key.type] = counts(key.type).increment(decision)
        seen[key] = item
        decisions.add(item)
        return item
    }

    public fun counts(): ImportCounts = totals

    public fun counts(type: KClass<*>): ImportCounts = totalsByType[type] ?: emptyCounts

    private fun ImportCounts.increment(decision: ImportDecision): ImportCounts =
        when (decision) {
            ImportDecision.NEW -> copy(created = created + 1)
            ImportDecision.UPDATED -> copy(updated = updated + 1)
            ImportDecision.UNCHANGED -> copy(unchanged = unchanged + 1)
            ImportDecision.REVIEW_REQUIRED -> copy(review = review + 1)
        }
}

private val emptyCounts = ImportCounts(0, 0, 0, 0)
