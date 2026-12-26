package us.myong.openhealth.domain.model

import java.time.DayOfWeek
import java.time.LocalTime

public typealias HealthcareServiceId = Id<HealthcareService>

public data class OpeningHours(
    public val days: ImmutableList<DayOfWeek>,
    public val opens: LocalTime,
    public val closes: LocalTime,
) {
    init {
        require(days.isNotEmpty() && days.distinct().size == days.size)
        require(opens < closes)
    }
}

public class HealthcareService(
    id: HealthcareServiceId = HealthcareServiceId(),
    public val name: String,
    public val provider: OrganizationId,
    public val categories: ImmutableList<CodeableConcept> = immutableListOf(),
    public val types: ImmutableList<CodeableConcept> = immutableListOf(),
    public val specialties: ImmutableList<CodeableConcept> = immutableListOf(),
    public val eligibility: ImmutableList<CodeableConcept> = immutableListOf(),
    public val locations: ImmutableList<LocationId> = immutableListOf(),
    public val contacts: ImmutableList<ContactPoint> = immutableListOf(),
    public val appointmentRequired: Boolean? = null,
    active: Boolean? = null,
    hours: ImmutableList<OpeningHours> = immutableListOf(),
    public val endpoints: ImmutableList<EndpointId> = immutableListOf(),
    allDay: ImmutableList<DayOfWeek> = immutableListOf(),
    closures: ImmutableList<ServiceClosure> = immutableListOf(),
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
) : AggregateRoot<HealthcareService>(id) {
    public var active: Boolean? = active
        private set
    public var availability: CareAvailability = CareAvailability(hours, allDay, closures)
        private set
    public val hours: ImmutableList<OpeningHours> get() = availability.hours

    init {
        require(name.isNotBlank())
        require(locations.distinct().size == locations.size && endpoints.distinct().size == endpoints.size)
        require(identifiers.distinct().size == identifiers.size)
    }

    public fun setActive(
        active: Boolean,
        context: ActionContext,
    ) {
        context.requireHuman()
        if (this.active == active) return
        this.active = active
        record(DirectoryActivityChanged(id, active, context))
    }

    public fun changeAvailability(
        replacement: CareAvailability,
        context: ActionContext,
    ) {
        check(active != false)
        context.requireHuman()
        if (availability == replacement) return
        availability = replacement
        record(AvailabilityChanged(id, context))
    }
}
