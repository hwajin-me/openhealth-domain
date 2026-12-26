package us.myong.openhealth.domain.model

public typealias MedicationDispenseId = Id<MedicationDispense>

public enum class DispenseStatus {
    PREPARATION,
    IN_PROGRESS,
    CANCELLED,
    ON_HOLD,
    COMPLETED,
    ENTERED_IN_ERROR,
    STOPPED,
    DECLINED,
    UNKNOWN,
}

public class MedicationDispense(
    id: MedicationDispenseId = MedicationDispenseId(),
    public val status: DispenseStatus,
    public val medication: MedicationChoice,
    public val patientId: PatientId? = null,
    public val encounterId: EncounterId? = null,
    public val prescriptions: ImmutableList<MedicationRequestId> = immutableListOf(),
    public val performer: CareProvider? = null,
    public val quantity: Quantity? = null,
    public val daysSupply: Quantity? = null,
    public val prepared: ClinicalTime? = null,
    public val handedOver: ClinicalTime? = null,
    public val dosages: ImmutableList<Dosage> = immutableListOf(),
    public val substituted: Boolean? = null,
) : AggregateRoot<MedicationDispense>(id) {
    init {
        require(prepared == null || handedOver == null || !handedOver.precedes(prepared))
    }

    init {
        quantity?.requirePositiveAmount()
        daysSupply?.requirePositiveAmount()
    }
}
