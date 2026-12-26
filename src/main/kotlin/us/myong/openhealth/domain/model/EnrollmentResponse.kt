package us.myong.openhealth.domain.model

public typealias EnrollmentResponseId = Id<EnrollmentResponse>

public class EnrollmentResponse(
    id: EnrollmentResponseId = EnrollmentResponseId(),
    public val status: FinancialStatus,
    public val request: EnrollmentRequestId,
    public val outcome: ProcessingOutcome,
    public val disposition: String? = null,
    public val created: ClinicalTime? = null,
    public val organization: OrganizationId? = null,
) : AggregateRoot<EnrollmentResponse>(id) {
    init {
        require(disposition == null || disposition.isNotBlank())
    }
}
