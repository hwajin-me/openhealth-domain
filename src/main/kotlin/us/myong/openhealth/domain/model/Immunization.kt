package us.myong.openhealth.domain.model

public typealias ImmunizationId = Id<Immunization>

public enum class ImmunizationStatus { COMPLETED, ENTERED_IN_ERROR, NOT_DONE }

public sealed interface ImmunizationOccurrence {
    public data class Dated(
        public val time: ClinicalTime,
    ) : ImmunizationOccurrence

    public data class Reported(
        public val description: String,
    ) : ImmunizationOccurrence {
        init {
            require(description.isNotBlank())
        }
    }
}

public data class VaccinationProtocol(
    public val diseases: ImmutableList<CodeableConcept>,
    public val doseNumber: Int,
    public val seriesDoses: Int? = null,
    public val series: String? = null,
) {
    init {
        require(diseases.isNotEmpty())
        require(doseNumber > 0 && (seriesDoses == null || seriesDoses > 0))
        require(series == null || series.isNotBlank())
    }
}

public class Immunization(
    id: ImmunizationId = ImmunizationId(),
    public val patientId: PatientId,
    public val vaccine: CodeableConcept,
    public val status: ImmunizationStatus,
    public val occurrence: ImmunizationOccurrence,
    public val statusReason: CodeableConcept? = null,
    public val encounterId: EncounterId? = null,
    public val primarySource: Boolean? = null,
    public val manufacturer: OrganizationId? = null,
    public val batch: Batch? = null,
    public val dose: Quantity? = null,
    public val route: CodeableConcept? = null,
    public val site: CodeableConcept? = null,
    public val performers: ImmutableList<CareProvider> = immutableListOf(),
    public val protocols: ImmutableList<VaccinationProtocol> = immutableListOf(),
) : AggregateRoot<Immunization>(id) {
    init {
        require(status != ImmunizationStatus.NOT_DONE || dose == null)
        dose?.requirePositiveAmount()
    }
}
