package us.myong.openhealth.domain.model

public typealias EnrollmentRequestId = Id<EnrollmentRequest>

public class EnrollmentRequest(
    id: EnrollmentRequestId = EnrollmentRequestId(),
    public val status: FinancialStatus,
    public val candidate: PatientId,
    public val coverage: CoverageId,
    public val insurer: OrganizationId,
    public val created: ClinicalTime? = null,
    public val provider: CareProvider? = null,
) : AggregateRoot<EnrollmentRequest>(id)
