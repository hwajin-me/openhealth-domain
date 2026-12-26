package us.myong.openhealth.domain.model

public typealias MedicationAdministrationId = Id<MedicationAdministration>

public enum class AdministrationStatus {
    IN_PROGRESS,
    NOT_DONE,
    ON_HOLD,
    COMPLETED,
    ENTERED_IN_ERROR,
    STOPPED,
    UNKNOWN,
}

public data class AdministeredDose(
    public val amount: Quantity? = null,
    public val rate: Ratio? = null,
    public val description: String? = null,
    public val route: CodeableConcept? = null,
    public val site: CodeableConcept? = null,
    public val method: CodeableConcept? = null,
) {
    init {
        require(description == null || description.isNotBlank())
        require(amount != null || rate != null || description != null)
        amount?.requirePositiveAmount()
        rate?.numerator?.requirePositiveAmount()
        rate?.denominator?.requirePositiveAmount()
    }
}

public class MedicationAdministration(
    id: MedicationAdministrationId = MedicationAdministrationId(),
    public val patientId: PatientId,
    public val medication: MedicationChoice,
    public val status: AdministrationStatus,
    public val effective: ClinicalTiming,
    public val requestId: MedicationRequestId? = null,
    public val encounterId: EncounterId? = null,
    public val statusReasons: ImmutableList<CodeableConcept> = immutableListOf(),
    public val performers: ImmutableList<CareProvider> = immutableListOf(),
    public val dose: AdministeredDose? = null,
) : AggregateRoot<MedicationAdministration>(id) {
    init {
        require(status != AdministrationStatus.NOT_DONE || dose == null)
    }
}
