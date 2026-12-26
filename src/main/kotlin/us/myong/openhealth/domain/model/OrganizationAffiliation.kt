package us.myong.openhealth.domain.model

public typealias OrganizationAffiliationId = Id<OrganizationAffiliation>

public class OrganizationAffiliation(
    id: OrganizationAffiliationId = OrganizationAffiliationId(),
    public val organization: OrganizationId,
    public val partner: OrganizationId,
    public val roles: ImmutableList<CodeableConcept>,
    public val specialties: ImmutableList<CodeableConcept> = immutableListOf(),
    public val services: ImmutableList<HealthcareServiceId> = immutableListOf(),
    public val locations: ImmutableList<LocationId> = immutableListOf(),
    public val period: ClinicalPeriod? = null,
    active: Boolean? = null,
    public val endpoints: ImmutableList<EndpointId> = immutableListOf(),
    public val networks: ImmutableList<OrganizationId> = immutableListOf(),
    public val contacts: ImmutableList<ContactPoint> = immutableListOf(),
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
) : AggregateRoot<OrganizationAffiliation>(id) {
    public var active: Boolean? = active
        private set

    init {
        require(roles.isNotEmpty())
        require(organization != partner)
        require(networks.distinct().size == networks.size && services.distinct().size == services.size)
        require(locations.distinct().size == locations.size && endpoints.distinct().size == endpoints.size)
    }

    public fun hasRole(role: AffiliationRole): Boolean = roles.any(role::matches)

    public fun isCurrentOn(date: java.time.LocalDate): Boolean = active != false && period?.includes(date) != false

    public fun setActive(
        active: Boolean,
        context: ActionContext,
    ) {
        context.requireHuman()
        if (this.active == active) return
        this.active = active
        record(DirectoryActivityChanged(id, active, context))
    }
}
