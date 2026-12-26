package us.myong.openhealth.domain.model

public typealias ExplanationOfBenefitId = Id<ExplanationOfBenefit>

public enum class BenefitStatus { ACTIVE, CANCELLED, DRAFT, ENTERED_IN_ERROR }

public class ExplanationOfBenefit(
    id: ExplanationOfBenefitId = ExplanationOfBenefitId(),
    public val status: BenefitStatus,
    public val type: CodeableConcept,
    public val use: ClaimUse,
    public val patientId: PatientId,
    public val created: ClinicalTime,
    public val insurer: OrganizationId,
    public val provider: CareProvider,
    public val outcome: ProcessingOutcome,
    public val insurance: ImmutableList<ClaimInsurance>,
    public val claim: ClaimId? = null,
    public val response: ClaimResponseId? = null,
    public val period: ClinicalPeriod? = null,
    public val items: ImmutableList<ClaimLine> = immutableListOf(),
    public val adjudications: ImmutableList<Adjudication> = immutableListOf(),
    public val payment: Money? = null,
) : AggregateRoot<ExplanationOfBenefit>(id) {
    init {
        require(insurance.isNotEmpty())
        require(insurance.hasPrimaryCoverage())
        require(items.distinctBy { it.sequence }.size == items.size)
    }
}
