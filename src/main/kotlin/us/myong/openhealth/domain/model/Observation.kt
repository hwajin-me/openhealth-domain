package us.myong.openhealth.domain.model

import java.time.LocalTime
import java.time.OffsetDateTime

public typealias ObservationId = Id<Observation>

public enum class ObservationStatus {
    REGISTERED,
    PRELIMINARY,
    FINAL,
    AMENDED,
    CORRECTED,
    CANCELLED,
    ENTERED_IN_ERROR,
    UNKNOWN,
}

/** null means no result supplied. An explicit reason for absence is a result in its own right. */
public sealed interface ObservationResult {
    public data class Absent(
        public val reason: CodeableConcept,
    ) : ObservationResult

    public data class Measured(
        public val quantity: Quantity,
    ) : ObservationResult

    public data class Coded(
        public val concept: CodeableConcept,
    ) : ObservationResult

    public data class Text(
        public val value: String,
    ) : ObservationResult {
        init {
            require(value.isNotBlank())
        }
    }

    public data class Flag(
        public val value: Boolean,
    ) : ObservationResult

    public data class Count(
        public val value: Int,
    ) : ObservationResult

    public data class Range(
        public val range: QuantityRange,
    ) : ObservationResult

    public data class Proportion(
        public val ratio: Ratio,
    ) : ObservationResult

    public data class TimeOfDay(
        public val time: LocalTime,
    ) : ObservationResult

    public data class Timed(
        public val time: ClinicalTiming,
    ) : ObservationResult

    public data class Sampled(
        public val data: SampledData,
    ) : ObservationResult
}

public data class ReferenceRange(
    public val bounds: QuantityRange? = null,
    public val text: String? = null,
    public val type: CodeableConcept? = null,
    public val appliesTo: ImmutableList<CodeableConcept> = immutableListOf(),
    public val age: QuantityRange? = null,
) {
    init {
        require(text == null || text.isNotBlank())
        require(bounds != null || text != null)
    }
}

public data class ObservationComponent(
    public val code: CodeableConcept,
    public val result: ObservationResult? = null,
    public val interpretations: ImmutableList<CodeableConcept> = immutableListOf(),
    public val referenceRanges: ImmutableList<ReferenceRange> = immutableListOf(),
)

public class Observation(
    id: ObservationId = ObservationId(),
    public val patientId: PatientId,
    public val code: CodeableConcept,
    status: ObservationStatus,
    public val result: ObservationResult? = null,
    public val components: ImmutableList<ObservationComponent> = immutableListOf(),
    public val members: ImmutableList<ObservationId> = immutableListOf(),
    public val categories: ImmutableList<CodeableConcept> = immutableListOf(),
    public val encounterId: EncounterId? = null,
    public val basedOn: ServiceRequestId? = null,
    effective: ClinicalTiming? = null,
    public val issuedAt: OffsetDateTime? = null,
    public val performers: ImmutableList<CareProvider> = immutableListOf(),
    public val interpretations: ImmutableList<CodeableConcept> = immutableListOf(),
    public val bodySite: CodeableConcept? = null,
    public val method: CodeableConcept? = null,
    public val specimenId: SpecimenId? = null,
    public val referenceRanges: ImmutableList<ReferenceRange> = immutableListOf(),
    derivedFrom: ImmutableList<ObservationId> = immutableListOf(),
    public val measurement: MeasurementSource? = null,
    public val device: RecordLink<*>? = measurement?.deviceId?.let { RecordLink(Device::class, it) },
    sources: ImmutableList<RecordLink<*>> = immutableListOf(),
) : AggregateRoot<Observation>(id) {
    public val effective: ClinicalTiming? = effective ?: measurement?.timing
    public val sources: ImmutableList<RecordLink<*>> =
        ImmutableList(sources + derivedFrom.map { RecordLink(Observation::class, it) })
    public val derivedFrom: ImmutableList<ObservationId>
        get() = ImmutableList(sources.filter { it.type == Observation::class }.map { ObservationId(it.id.value) })

    init {
        require(measurement == null || (measurement.patientId == patientId && this.effective == measurement.timing))
        require(device == null || device.type == Device::class || device.type == DeviceMetric::class)
        measurement?.deviceId?.let { require(device == RecordLink(Device::class, it)) }
        require(this.sources.all { it.type in observationSources })
        require(this.sources.distinct().size == this.sources.size && members.distinct().size == members.size)
        require(id !in members && id !in this.derivedFrom)
        if (result != null && result !is ObservationResult.Absent) {
            require(components.none { it.code.overlaps(code) }) { "The component already carries this value" }
        }
    }

    public var status: ObservationStatus = status
        private set

    internal val hasFindings: Boolean
        get() = result != null || components.any { it.result != null } || members.isNotEmpty()

    public fun confirm() {
        check(status == ObservationStatus.PRELIMINARY || status == ObservationStatus.REGISTERED)
        check(hasFindings) { "No findings to confirm" }
        status = ObservationStatus.FINAL
    }
}

private val observationSources =
    setOf(
        DocumentReference::class,
        ImagingStudy::class,
        Media::class,
        QuestionnaireResponse::class,
        Observation::class,
        MolecularSequence::class,
    )

internal fun CodeableConcept.overlaps(other: CodeableConcept): Boolean =
    codings.any { coding ->
        other.codings.any {
            it.system == coding.system &&
                it.code == coding.code &&
                (it.version == null || coding.version == null || it.version == coding.version)
        }
    }
