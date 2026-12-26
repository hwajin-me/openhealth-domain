package us.myong.openhealth.domain.model

public typealias OrganizationId = Id<Organization>

public class Organization(
    id: OrganizationId = OrganizationId(),
    public val name: String? = null,
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    public val types: ImmutableList<CodeableConcept> = immutableListOf(),
    public val addresses: ImmutableList<Address> = immutableListOf(),
    public val contacts: ImmutableList<ContactPoint> = immutableListOf(),
    parent: OrganizationId? = null,
    active: Boolean? = null,
    public val aliases: ImmutableList<String> = immutableListOf(),
    public val endpoints: ImmutableList<EndpointId> = immutableListOf(),
    facility: FacilityDetails? = null,
) : AggregateRoot<Organization>(id) {
    public var parent: OrganizationId? = parent
        private set
    public var active: Boolean? = active
        private set
    public var facility: FacilityDetails? = facility
        private set

    init {
        require(name == null || name.isNotBlank())
        require(name != null || identifiers.isNotEmpty())
        require(parent != id) { "An organization cannot be its own parent" }
        require(contacts.none { it.use == ContactUse.HOME } && addresses.none { it.use == AddressUse.HOME })
        require(aliases.none(String::isBlank) && aliases.distinct().size == aliases.size)
        require(endpoints.distinct().size == endpoints.size)
    }

    public fun hasType(type: OrganizationType): Boolean = types.any(type::matches)

    public fun setActive(
        active: Boolean,
        context: ActionContext,
    ) {
        context.requireHuman()
        if (this.active == active) return
        this.active = active
        record(DirectoryActivityChanged(id, active, context))
    }

    public fun updateFacility(
        replacement: FacilityDetails,
        context: ActionContext,
    ) {
        check(active != false)
        val before = facility
        if (before == replacement) return
        if (context.actorType == ActorType.CONNECTOR || context.actorType == ActorType.BATCH_WORKER) {
            require(context.source == RecordSource.PROVIDER_IMPORT)
            val updated = requireNotNull(replacement.sourceUpdatedAt)
            require(before?.sourceUpdatedAt?.let { updated > it } != false)
            val sourceId = requireNotNull(replacement.ykiho)
            require(before?.ykiho?.sameValue(sourceId) != false)
        } else {
            context.requireHuman()
        }
        facility = replacement
        record(FacilityDetailsChanged(id, context))
    }

    /** The caller supplies the complete path from proposed parent to root. An empty path detaches the unit. */
    public fun moveUnder(
        ancestors: List<Organization>,
        context: ActionContext,
    ) {
        context.requireHuman()
        check(active != false)
        require(ancestors.distinct().size == ancestors.size)
        require(ancestors.none { it.id == id || it.active == false })
        require(ancestors.zipWithNext().all { (child, above) -> child.parent == above.id })
        require(ancestors.lastOrNull()?.parent == null)
        val next = ancestors.firstOrNull()?.id
        if (parent == next) return
        val changed = OrganizationMoved(id, parent, next, context)
        parent = next
        record(changed)
    }
}
