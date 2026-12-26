package us.myong.openhealth.domain.model

import java.time.OffsetDateTime

public typealias ImagingStudyId = Id<ImagingStudy>

public enum class ImagingStudyStatus { REGISTERED, AVAILABLE, CANCELLED, ENTERED_IN_ERROR, UNKNOWN }

/** DICOM frame numbers are one-based. They are independent of series and instance numbers. */
public data class ImagingFrame(
    public val studyId: ImagingStudyId,
    public val series: DicomUid,
    public val instance: DicomUid,
    public val number: Int = 1,
) {
    init {
        require(number > 0)
    }
}

@JvmInline
public value class DicomUid(
    public val value: String,
) {
    init {
        require(value.length in 1..64)
        require(
            value.split('.').all { part ->
                part.isNotEmpty() && part.all { it in '0'..'9' } && (part.length == 1 || part.first() != '0')
            },
        )
    }
}

public data class ImagingInstance(
    public val uid: DicomUid,
    public val sopClass: Coding,
    public val number: Int? = null,
    public val frames: Int? = null,
) {
    init {
        require(number == null || number >= 0)
        require(frames == null || frames > 0)
    }
}

public data class ImagingSeries(
    public val uid: DicomUid,
    public val modality: Coding,
    public val instances: ImmutableList<ImagingInstance> = immutableListOf(),
    public val number: Int? = null,
    public val bodySite: Coding? = null,
    public val laterality: Coding? = null,
    public val started: OffsetDateTime? = null,
    public val description: String? = null,
    public val endpoints: ImmutableList<EndpointId> = immutableListOf(),
    public val performers: ImmutableList<CareProvider> = immutableListOf(),
) {
    private val instancesByUid = instances.associateBy { it.uid }

    internal fun instance(uid: DicomUid): ImagingInstance? = instancesByUid[uid]

    public val acquisition: ImagingModality? get() = modality.knownTerm as? ImagingModality
    public val side: BodyLaterality? get() = laterality?.knownTerm as? BodyLaterality

    init {
        require(number == null || number >= 0)
        require(description == null || description.isNotBlank())
        require(endpoints.distinct().size == endpoints.size)
        require(instancesByUid.size == instances.size)
        require(instances.none { it.uid == uid })
    }
}

public data class ImagingStudyStatusChanged(
    override val aggregateId: ImagingStudyId,
    public val previous: ImagingStudyStatus,
    public val status: ImagingStudyStatus,
    public val context: ActionContext,
) : DomainEvent<ImagingStudy>

public class ImagingStudy(
    id: ImagingStudyId = ImagingStudyId(),
    public val patientId: PatientId,
    status: ImagingStudyStatus,
    public val studyUid: DicomUid,
    public val accession: Identifier? = null,
    public val encounterId: EncounterId? = null,
    public val started: OffsetDateTime? = null,
    public val modalities: ImmutableList<Coding> = immutableListOf(),
    series: ImmutableList<ImagingSeries> = immutableListOf(),
    public val basedOn: ImmutableList<ServiceRequestId> = immutableListOf(),
    public val referrer: CareProvider? = null,
    public val description: String? = null,
    public val procedures: ImmutableList<CodeableConcept> = immutableListOf(),
    public val reasons: ImmutableList<CodeableConcept> = immutableListOf(),
    public val interpreters: ImmutableList<CareProvider> = immutableListOf(),
    public val location: LocationId? = null,
    public val endpoints: ImmutableList<EndpointId> = immutableListOf(),
) : AggregateRoot<ImagingStudy>(id) {
    public var status: ImagingStudyStatus = status
        private set
    public var series: ImmutableList<ImagingSeries> = series
        private set
    private val seriesByUid = series.associateByTo(mutableMapOf()) { it.uid }
    public val listedInstances: Int get() = series.sumOf { it.instances.size }

    init {
        require(description == null || description.isNotBlank())
        require(endpoints.distinct().size == endpoints.size)
        require(basedOn.distinct().size == basedOn.size)
        validateSeries(series)
    }

    /** SOP class, modality and endpoint identifiers may be shared. Instance identifiers may not. */
    internal fun instanceUids(): Sequence<DicomUid> = instanceUids(series)

    private fun instanceUids(groups: List<ImagingSeries>): Sequence<DicomUid> =
        sequence {
            yield(studyUid)
            for (group in groups) {
                yield(group.uid)
                for (image in group.instances) yield(image.uid)
            }
        }

    private fun validateSeries(groups: List<ImagingSeries>) {
        val used = mutableSetOf<DicomUid>()
        require(instanceUids(groups).all(used::add)) { "Repeated DICOM UID" }
        for (group in groups) {
            require(modalities.isEmpty() || modalities.any { it.sameCode(group.modality) })
        }
    }

    public fun addSeries(group: ImagingSeries) {
        check(status == ImagingStudyStatus.REGISTERED)
        val next = ImmutableList(series + group)
        validateSeries(next)
        series = next
        seriesByUid[group.uid] = group
    }

    public fun makeAvailable(context: ActionContext) {
        check(status == ImagingStudyStatus.REGISTERED)
        check(listedInstances > 0 || endpoints.isNotEmpty() || series.any { it.endpoints.isNotEmpty() })
        transition(ImagingStudyStatus.AVAILABLE, context)
    }

    public fun cancel(context: ActionContext) {
        check(status == ImagingStudyStatus.REGISTERED)
        context.requireHuman()
        transition(ImagingStudyStatus.CANCELLED, context)
    }

    public fun markEnteredInError(context: ActionContext) {
        check(status != ImagingStudyStatus.ENTERED_IN_ERROR)
        context.requireHuman()
        transition(ImagingStudyStatus.ENTERED_IN_ERROR, context)
    }

    private fun transition(
        next: ImagingStudyStatus,
        context: ActionContext,
    ) {
        require(context.recordedAt >= context.occurredAt)
        val change = ImagingStudyStatusChanged(id, status, next, context)
        status = next
        record(change)
    }

    public fun contains(frame: ImagingFrame): Boolean = resolveSeries(frame) != null

    internal fun resolveSeries(frame: ImagingFrame): ImagingSeries? {
        if (frame.studyId != id) return null
        val group = seriesByUid[frame.series] ?: return null
        val instance = group.instance(frame.instance) ?: return null
        return group.takeIf { frame.number <= (instance.frames ?: 1) }
    }
}

private fun Coding.sameCode(other: Coding): Boolean =
    system == other.system &&
        code == other.code &&
        (version == null || other.version == null || version == other.version)
