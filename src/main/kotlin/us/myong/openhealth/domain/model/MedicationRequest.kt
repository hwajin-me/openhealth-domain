package us.myong.openhealth.domain.model

public typealias MedicationRequestId = Id<MedicationRequest>

public enum class MedicationRequestStatus {
    ACTIVE,
    ON_HOLD,
    CANCELLED,
    COMPLETED,
    ENTERED_IN_ERROR,
    STOPPED,
    DRAFT,
    UNKNOWN,
}

public data class DispensingInstructions(
    public val quantity: Quantity,
    public val repeats: Int? = null,
    public val validity: ClinicalPeriod? = null,
    public val dispenser: OrganizationId? = null,
) {
    init {
        quantity.requirePositiveAmount()
        require(repeats == null || repeats >= 0)
    }
}

public class MedicationRequest(
    id: MedicationRequestId = MedicationRequestId(),
    public val patientId: PatientId,
    public val medication: MedicationChoice,
    status: MedicationRequestStatus,
    public val intent: RequestIntent,
    public val priority: RequestPriority? = null,
    public val doNotPerform: Boolean? = null,
    public val authoredAt: ClinicalTime? = null,
    public val requester: CareProvider? = null,
    public val encounterId: EncounterId? = null,
    public val reasons: ImmutableList<ConditionId> = immutableListOf(),
    public val dosages: ImmutableList<Dosage> = immutableListOf(),
    public val dispense: DispensingInstructions? = null,
    public val priorPrescription: MedicationRequestId? = null,
) : AggregateRoot<MedicationRequest>(id) {
    init {
        require(intent != RequestIntent.DIRECTIVE)
        require(priorPrescription != id)
    }

    public var status: MedicationRequestStatus = status
        private set

    public fun activate() {
        check(status == MedicationRequestStatus.DRAFT || status == MedicationRequestStatus.ON_HOLD)
        status = MedicationRequestStatus.ACTIVE
    }

    public fun suspendTreatment() {
        check(status == MedicationRequestStatus.ACTIVE)
        status = MedicationRequestStatus.ON_HOLD
    }

    public fun stop() {
        check(status == MedicationRequestStatus.ACTIVE || status == MedicationRequestStatus.ON_HOLD)
        status = MedicationRequestStatus.STOPPED
    }
}
