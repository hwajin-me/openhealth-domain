package us.myong.openhealth.domain.model

public typealias LocationId = Id<Location>

public enum class LocationStatus { ACTIVE, SUSPENDED, INACTIVE }

public data class Coordinates(
    public val latitude: Double,
    public val longitude: Double,
) {
    init {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0)
    }
}

public class Location(
    id: LocationId = LocationId(),
    public val name: String,
    status: LocationStatus? = null,
    public val type: CodeableConcept? = null,
    public val address: Address? = null,
    public val position: Coordinates? = null,
    public val managingOrganization: OrganizationId? = null,
    public val partOf: LocationId? = null,
    public val mode: LocationMode? = null,
    public val physicalType: CodeableConcept? = null,
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    public val contacts: ImmutableList<ContactPoint> = immutableListOf(),
    public val endpoints: ImmutableList<EndpointId> = immutableListOf(),
    public val availability: CareAvailability = CareAvailability(),
) : AggregateRoot<Location>(id) {
    public var status: LocationStatus? = status
        private set
    public val physicalKind: LocationPhysicalType?
        get() = physicalType?.let { term -> LocationPhysicalType.entries.singleOrNull { it.matches(term) } }

    init {
        require(name.isNotBlank() && partOf != id)
        require(endpoints.distinct().size == endpoints.size)
    }

    public fun changeStatus(
        status: LocationStatus,
        context: ActionContext,
    ) {
        context.requireHuman()
        if (this.status == status) return
        this.status = status
        record(LocationStatusChanged(id, status, context))
    }
}

public data class LocationStatusChanged(
    override val aggregateId: LocationId,
    public val status: LocationStatus,
    public val context: ActionContext,
) : DomainEvent<Location>
