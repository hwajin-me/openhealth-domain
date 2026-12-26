package us.myong.openhealth.domain.model

public typealias InsurancePlanId = Id<InsurancePlan>

public class InsurancePlan(
    id: InsurancePlanId = InsurancePlanId(),
    public val name: String,
    public val status: PublicationStatus? = null,
    public val owner: OrganizationId? = null,
    public val administrator: OrganizationId? = null,
    public val period: ClinicalPeriod? = null,
    public val coverageAreas: ImmutableList<LocationId> = immutableListOf(),
    public val networks: ImmutableList<OrganizationId> = immutableListOf(),
    public val benefits: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<InsurancePlan>(id) {
    init {
        require(name.isNotBlank())
    }
}
