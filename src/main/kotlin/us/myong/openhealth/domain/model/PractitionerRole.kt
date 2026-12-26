package us.myong.openhealth.domain.model

import java.time.LocalDate

public typealias PractitionerRoleId = Id<PractitionerRole>

public class PractitionerRole(
    id: PractitionerRoleId = PractitionerRoleId(),
    public val practitionerId: PractitionerId?,
    public val organizationId: OrganizationId?,
    public val roles: ImmutableList<CodeableConcept> = immutableListOf(),
    public val specialties: ImmutableList<CodeableConcept> = immutableListOf(),
    public val locations: ImmutableList<LocationId> = immutableListOf(),
    public val period: ClinicalPeriod? = null,
    public val contacts: ImmutableList<ContactPoint> = immutableListOf(),
    active: Boolean? = null,
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    public val services: ImmutableList<HealthcareServiceId> = immutableListOf(),
    public val endpoints: ImmutableList<EndpointId> = immutableListOf(),
    availability: CareAvailability = CareAvailability(),
) : AggregateRoot<PractitionerRole>(id) {
    public var active: Boolean? = active
        private set
    public var availability: CareAvailability = availability
        private set
    public val isDoctor: Boolean get() = hasRole(PractitionerRoleCode.DOCTOR)

    init {
        require(practitionerId != null || organizationId != null)
        require(locations.distinct().size == locations.size && services.distinct().size == services.size)
        require(endpoints.distinct().size == endpoints.size && identifiers.distinct().size == identifiers.size)
    }

    public fun hasRole(role: PractitionerRoleCode): Boolean = roles.any(role::matches)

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

    public fun isCurrentOn(date: LocalDate): Boolean = active != false && period?.includes(date) != false

    public fun isAssignedTo(
        practitioner: Practitioner,
        date: LocalDate,
    ): Boolean = practitionerId == practitioner.id && practitioner.active != false && isCurrentOn(date)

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

public sealed interface CareProvider {
    public data class Individual(
        public val practitionerId: PractitionerId,
    ) : CareProvider

    public data class Role(
        public val roleId: PractitionerRoleId,
    ) : CareProvider

    public data class Institution(
        public val organizationId: OrganizationId,
    ) : CareProvider
}
