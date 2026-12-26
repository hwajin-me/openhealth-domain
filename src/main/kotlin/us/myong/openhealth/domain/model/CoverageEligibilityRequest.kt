package us.myong.openhealth.domain.model

public typealias CoverageEligibilityRequestId = Id<CoverageEligibilityRequest>

public class CoverageEligibilityRequest(
    id: CoverageEligibilityRequestId = CoverageEligibilityRequestId(),
    public val status: FinancialStatus,
    public val purposes: ImmutableList<EligibilityPurpose>,
    public val patientId: PatientId,
    public val created: ClinicalTime,
    public val insurer: OrganizationId,
    public val provider: CareProvider? = null,
    public val serviced: ClinicalTiming? = null,
    public val insurance: ImmutableList<CoverageId> = immutableListOf(),
    public val services: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<CoverageEligibilityRequest>(id) {
    init {
        require(purposes.isNotEmpty())
    }
}
