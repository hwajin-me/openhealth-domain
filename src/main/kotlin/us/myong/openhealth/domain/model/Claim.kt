package us.myong.openhealth.domain.model

public typealias ClaimId = Id<Claim>

public class Claim(
    id: ClaimId = ClaimId(),
    public val status: FinancialStatus,
    public val type: CodeableConcept,
    public val use: ClaimUse,
    public val patientId: PatientId,
    public val created: ClinicalTime,
    public val provider: CareProvider,
    public val priority: CodeableConcept,
    public val insurance: ImmutableList<ClaimInsurance>,
    public val insurer: OrganizationId? = null,
    public val period: ClinicalPeriod? = null,
    public val diagnoses: ImmutableList<ConditionId> = immutableListOf(),
    public val procedures: ImmutableList<ProcedureId> = immutableListOf(),
    public val items: ImmutableList<ClaimLine> = immutableListOf(),
    public val total: Money? = null,
) : AggregateRoot<Claim>(id) {
    init {
        require(insurance.isNotEmpty())
        require(insurance.hasPrimaryCoverage())
        require(items.distinctBy { it.sequence }.size == items.size)
        require(total == null || items.mapNotNull { it.net }.all { it.currency == total.currency })
    }
}
