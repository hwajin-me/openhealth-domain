package us.myong.openhealth.domain.service

import us.myong.openhealth.domain.model.Appointment
import us.myong.openhealth.domain.model.AppointmentSchedule
import us.myong.openhealth.domain.model.AvailabilityStatus
import us.myong.openhealth.domain.model.CodeableConcept
import us.myong.openhealth.domain.model.Coding
import us.myong.openhealth.domain.model.DoctorAssignment
import us.myong.openhealth.domain.model.HealthcareService
import us.myong.openhealth.domain.model.Location
import us.myong.openhealth.domain.model.LocationMode
import us.myong.openhealth.domain.model.LocationStatus
import us.myong.openhealth.domain.model.Organization
import us.myong.openhealth.domain.model.ParticipationStatus
import us.myong.openhealth.domain.model.Practitioner
import us.myong.openhealth.domain.model.PractitionerRole
import us.myong.openhealth.domain.model.Slot
import us.myong.openhealth.domain.model.overlaps
import us.myong.openhealth.domain.model.reference
import java.time.ZoneId

/** A single-doctor outpatient visit. Validate all supplied snapshots before reserving the slot. */
public object OutpatientBooking {
    public fun book(
        appointment: Appointment,
        slot: Slot,
        schedule: AppointmentSchedule,
        practitioner: Practitioner,
        role: PractitionerRole,
        facility: Organization,
        service: HealthcareService,
        location: Location,
        zone: ZoneId,
        department: Organization? = null,
        qualification: Coding? = null,
    ): DoctorAssignment {
        val window = slot.window
        val start = window.start.atZoneSameInstant(zone).toOffsetDateTime()
        val last =
            window.end
                .minusNanos(1)
                .atZoneSameInstant(zone)
                .toOffsetDateTime()
        val assignment =
            DoctorDirectory.forVisit(practitioner, role, facility, start, last, department, qualification)
        require(schedule.active != false && slot.scheduleId == schedule.id)
        require(service.active != false && appointment.service == service.id)
        require(service.provider == facility.id || service.provider == department?.id)
        require(location.status == LocationStatus.ACTIVE && location.mode != LocationMode.KIND)
        location.managingOrganization?.let { require(it == facility.id || it == department?.id) }
        require(role.services.isEmpty() || service.id in role.services)
        require(role.locations.isEmpty() || location.id in role.locations)
        require(service.locations.isEmpty() || location.id in service.locations)
        schedule.planningHorizon?.let { period ->
            require(period.includes(start) && period.includes(last))
        }
        for (availability in listOf(role.availability, service.availability, location.availability)) {
            require(availability.during(window, zone) != AvailabilityStatus.CLOSED)
        }
        val staff = setOf(practitioner.reference(), role.reference())
        val actors = staff + service.reference() + location.reference()
        require(schedule.actors.all { it in actors })
        val attending = appointment.participants.filter { it.actor in staff && !it.informationOnly }
        require(attending.isNotEmpty() && attending.none { it.status == ParticipationStatus.DECLINED })
        for (participant in appointment.participants) {
            if (participant.actor.type == Location::class || participant.actor.type == HealthcareService::class) {
                require(participant.actor in actors && participant.status != ParticipationStatus.DECLINED)
            }
        }
        requireCompatible(service.types, schedule.serviceTypes, slot.serviceTypes)
        requireCompatible(role.specialties, service.specialties, schedule.specialties)
        appointment.book(slot)
        return assignment
    }

    private fun requireCompatible(
        first: List<CodeableConcept>,
        second: List<CodeableConcept>,
        third: List<CodeableConcept>,
    ) {
        val groups = listOf(first, second, third).filter { it.isNotEmpty() }
        if (groups.size < 2) return
        // A single selection must work across all constraints, even when each pair has alternatives.
        require(
            groups[0].any { a ->
                groups[1].any { b ->
                    a.matches(b) && (groups.size == 2 || groups[2].any { a.matches(it) && b.matches(it) })
                }
            },
        )
    }

    private fun CodeableConcept.matches(other: CodeableConcept): Boolean = this == other || overlaps(other)
}
