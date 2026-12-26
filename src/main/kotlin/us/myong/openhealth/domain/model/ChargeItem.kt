package us.myong.openhealth.domain.model

public typealias ChargeItemId = Id<ChargeItem>

public enum class ChargeStatus { PLANNED, BILLABLE, NOT_BILLABLE, ABORTED, BILLED, ENTERED_IN_ERROR, UNKNOWN }

public class ChargeItem(
    id: ChargeItemId = ChargeItemId(),
    status: ChargeStatus,
    public val patientId: PatientId,
    public val code: CodeableConcept,
    public val account: AccountId? = null,
    public val encounter: EncounterId? = null,
    public val occurrence: ClinicalTiming? = null,
    public val organization: OrganizationId? = null,
    public val quantity: Quantity? = null,
    public val priceOverride: Money? = null,
    public val overrideReason: String? = null,
    public val service: RecordLink<*>? = null,
) : AggregateRoot<ChargeItem>(id) {
    init {
        require(overrideReason == null || overrideReason.isNotBlank())
    }

    public var status: ChargeStatus = status
        private set

    init {
        quantity?.requirePositiveAmount()
    }

    public fun markBilled() {
        check(status == ChargeStatus.BILLABLE)
        status = ChargeStatus.BILLED
    }
}
