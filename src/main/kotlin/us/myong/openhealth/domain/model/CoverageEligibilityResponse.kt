package us.myong.openhealth.domain.model

public typealias CoverageEligibilityResponseId = Id<CoverageEligibilityResponse>

public class CoverageEligibilityResponse(
    id: CoverageEligibilityResponseId = CoverageEligibilityResponseId(),
    public val status: FinancialStatus,
    public val purposes: ImmutableList<EligibilityPurpose>,
    public val patientId: PatientId,
    public val created: ClinicalTime,
    public val insurer: OrganizationId,
    public val request: CoverageEligibilityRequestId,
    public val outcome: ProcessingOutcome,
    public val insurance: ImmutableList<CoverageId> = immutableListOf(),
    public val inForce: Boolean? = null,
    public val authorizationRequired: Boolean? = null,
    public val errors: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<CoverageEligibilityResponse>(id) {
    init {
        require(purposes.isNotEmpty())
    }
}
