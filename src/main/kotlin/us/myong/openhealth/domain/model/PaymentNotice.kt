package us.myong.openhealth.domain.model

public typealias PaymentNoticeId = Id<PaymentNotice>

public class PaymentNotice(
    id: PaymentNoticeId = PaymentNoticeId(),
    public val status: FinancialStatus,
    public val created: ClinicalTime,
    public val payment: PaymentReconciliationId,
    public val recipient: OrganizationId,
    public val amount: Money,
    public val paymentStatus: CodeableConcept? = null,
    public val request: RecordLink<*>? = null,
    public val provider: CareProvider? = null,
) : AggregateRoot<PaymentNotice>(id)
