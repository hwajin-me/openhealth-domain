package us.myong.openhealth.domain.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.model.Appointment
import us.myong.openhealth.domain.model.AppointmentId
import us.myong.openhealth.domain.model.AppointmentParticipant
import us.myong.openhealth.domain.model.AppointmentSchedule
import us.myong.openhealth.domain.model.AppointmentScheduleId
import us.myong.openhealth.domain.model.AppointmentStatus
import us.myong.openhealth.domain.model.CareAvailability
import us.myong.openhealth.domain.model.ClinicalPeriod
import us.myong.openhealth.domain.model.ClinicalTime
import us.myong.openhealth.domain.model.Code
import us.myong.openhealth.domain.model.CodeableConcept
import us.myong.openhealth.domain.model.Coding
import us.myong.openhealth.domain.model.ConditionMedication
import us.myong.openhealth.domain.model.ConditionMedicationId
import us.myong.openhealth.domain.model.HealthcareService
import us.myong.openhealth.domain.model.HealthcareServiceId
import us.myong.openhealth.domain.model.Location
import us.myong.openhealth.domain.model.LocationId
import us.myong.openhealth.domain.model.LocationMode
import us.myong.openhealth.domain.model.LocationStatus
import us.myong.openhealth.domain.model.MemberConditionId
import us.myong.openhealth.domain.model.Namespace
import us.myong.openhealth.domain.model.Organization
import us.myong.openhealth.domain.model.OrganizationId
import us.myong.openhealth.domain.model.OrganizationType
import us.myong.openhealth.domain.model.ParticipantRequirement
import us.myong.openhealth.domain.model.ParticipationStatus
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.Practitioner
import us.myong.openhealth.domain.model.PractitionerId
import us.myong.openhealth.domain.model.PractitionerRole
import us.myong.openhealth.domain.model.PractitionerRoleCode
import us.myong.openhealth.domain.model.PractitionerRoleId
import us.myong.openhealth.domain.model.ProgressNote
import us.myong.openhealth.domain.model.ProgressNoteId
import us.myong.openhealth.domain.model.Qualification
import us.myong.openhealth.domain.model.RecordSource
import us.myong.openhealth.domain.model.ReferralInstitution
import us.myong.openhealth.domain.model.ServiceClosure
import us.myong.openhealth.domain.model.Slot
import us.myong.openhealth.domain.model.SlotId
import us.myong.openhealth.domain.model.SlotStatus
import us.myong.openhealth.domain.model.TimeWindow
import us.myong.openhealth.domain.model.TreatingFacility
import us.myong.openhealth.domain.model.immutableListOf
import us.myong.openhealth.domain.model.personalAction
import us.myong.openhealth.domain.model.reference
import java.time.OffsetDateTime
import java.time.ZoneId

private val start = OffsetDateTime.parse("2026-03-16T00:00:00Z")
private val visit = TimeWindow(start, start.plusMinutes(30))
private val needed = Coding(Code("md"), Namespace("urn:example:qualification"), version = "1")
private val action = personalAction("book")

private class ClinicVisit {
    val hospital =
        Organization(
            OrganizationId("hospital"),
            "Hospital",
            types = immutableListOf(OrganizationType.HEALTHCARE_PROVIDER.concept()),
        )
    val unit =
        Organization(
            OrganizationId("department"),
            "Department",
            types = immutableListOf(OrganizationType.DEPARTMENT.concept()),
            parent = hospital.id,
        )
    var room = Location(LocationId("room"), "Office", LocationStatus.ACTIVE, managingOrganization = unit.id)
    var service =
        HealthcareService(
            HealthcareServiceId("clinic"),
            "Clinic",
            unit.id,
            locations = immutableListOf(room.id),
        )

    fun clinician(
        validity: ClinicalPeriod? = null,
        active: Boolean? = null,
    ) = Practitioner(
        PractitionerId("dr"),
        qualifications =
            immutableListOf(
                Qualification(CodeableConcept(immutableListOf(needed)), validDuring = validity),
            ),
        active = active,
    )

    var doctor = clinician()
    var role =
        PractitionerRole(
            PractitionerRoleId("staff"),
            doctor.id,
            unit.id,
            immutableListOf(PractitionerRoleCode.DOCTOR.concept()),
            locations = immutableListOf(room.id),
            services = immutableListOf(service.id),
        )
    var schedule =
        AppointmentSchedule(
            AppointmentScheduleId("schedule"),
            immutableListOf(role.reference(), service.reference(), room.reference()),
        )
    var slot = Slot(SlotId("slot"), schedule.id, visit, SlotStatus.FREE)
    var request =
        Appointment(
            AppointmentId("visit"),
            AppointmentStatus.PROPOSED,
            immutableListOf(AppointmentParticipant(role.reference(), ParticipationStatus.ACCEPTED)),
            service = service.id,
        )

    fun book(qualification: Coding? = needed) =
        OutpatientBooking.book(
            request,
            slot,
            schedule,
            doctor,
            role,
            hospital,
            service,
            room,
            ZoneId.of("Asia/Seoul"),
            unit,
            qualification,
        )

    fun rejected() {
        shouldThrow<IllegalArgumentException> { book() }
        request.status shouldBe AppointmentStatus.PROPOSED
        slot.status shouldBe SlotStatus.FREE
        slot.reservedFor shouldBe null
    }
}

class OutpatientBookingTest :
    FunSpec({
        test("a clinic booking binds the department and doctor, cancellation releases the slot") {
            with(ClinicVisit()) {
                val horizon = ClinicalPeriod(ClinicalTime.At(start), ClinicalTime.At(visit.end))
                schedule = AppointmentSchedule(schedule.id, schedule.actors, planningHorizon = horizon)
                val attribution = book()
                attribution.facilityId shouldBe hospital.id
                attribution.departmentId shouldBe unit.id
                attribution.practitionerId shouldBe doctor.id
                attribution.roleId shouldBe role.id
                request.status shouldBe AppointmentStatus.BOOKED
                slot.reservedFor shouldBe request.id
                request.cancel(slot, CodeableConcept(text = "Rescheduled"))
                slot.status shouldBe SlotStatus.FREE
                slot.reservedFor shouldBe null
            }
        }

        test("a directly employed physician can be booked without a department or a credential filter") {
            with(ClinicVisit()) {
                val period = ClinicalPeriod(start = ClinicalTime.At(start))
                role = PractitionerRole(role.id, doctor.id, hospital.id, role.roles, period = period)
                service = HealthcareService(service.id, "Clinic", hospital.id)
                room = Location(room.id, "Room", LocationStatus.ACTIVE, managingOrganization = hospital.id)
                val expected = DoctorDirectory.assignment(doctor, role, hospital, start.toLocalDate())
                val assignment =
                    OutpatientBooking.book(
                        request,
                        slot,
                        schedule,
                        doctor,
                        role,
                        hospital,
                        service,
                        room,
                        ZoneId.of("Asia/Seoul"),
                    )
                assignment shouldBe expected
                service.hours.isEmpty() shouldBe true
            }
        }

        test("attribution survives inactive staff without overwriting historical text") {
            with(ClinicVisit()) {
                val on = start.toLocalDate()
                val assignment = DoctorDirectory.assignment(doctor, role, hospital, on, unit, needed)
                role.setActive(false, action)
                rejected()
                val old = TreatingFacility("Old name", hospital.id, physicianName = "Old label", doctor = assignment)
                old.physicianName shouldBe "Old label"
                old.doctor?.roleId shouldBe role.id
                ReferralInstitution(hospital.id, doctor = assignment).doctor shouldBe assignment
                shouldThrow<IllegalArgumentException> { old.copy(organization = unit.id) }
                shouldThrow<IllegalArgumentException> { ReferralInstitution(unit.id, doctor = assignment) }
                val patient = PatientId("patient")
                val condition = MemberConditionId("condition")
                val note = ProgressNote(ProgressNoteId("note"), patient, condition, on, attending = assignment)
                note.attending shouldBe assignment
                shouldThrow<IllegalArgumentException> {
                    ProgressNote(ProgressNoteId("new"), patient, condition, on.plusDays(1), attending = assignment)
                }
                val medication =
                    ConditionMedication(
                        ConditionMedicationId("drug"),
                        patient,
                        condition,
                        "Sample",
                        RecordSource.MANUAL,
                        prescribedBy = "Historical label",
                        prescriber = assignment,
                    )
                medication.prescriber shouldBe assignment
                medication.prescribedBy shouldBe "Historical label"
            }
        }

        test("inactive practitioners, hospitals, departments and services block reservation") {
            ClinicVisit().apply { doctor = clinician(active = false) }.rejected()
            ClinicVisit().apply { hospital.setActive(false, action) }.rejected()
            ClinicVisit().apply { unit.setActive(false, action) }.rejected()
            ClinicVisit().apply { service.setActive(false, action) }.rejected()
        }

        test("a different employer, missing doctor role or other practitioner cannot supply the assignment") {
            with(ClinicVisit()) {
                val on = start.toLocalDate()
                shouldThrow<IllegalArgumentException> { DoctorDirectory.assignment(doctor, role, hospital, on) }
                val outside =
                    Organization(
                        OrganizationId("outside"),
                        "Other",
                        types = hospital.types,
                    )
                shouldThrow<IllegalArgumentException> { DoctorDirectory.assignment(doctor, role, outside, on, unit) }
                val nurse = PractitionerRoleCode.NURSE.concept()
                role = PractitionerRole(role.id, doctor.id, unit.id, immutableListOf(nurse))
                rejected()
            }
            ClinicVisit()
                .apply {
                    role = PractitionerRole(role.id, PractitionerId("other"), unit.id, role.roles)
                }.rejected()
        }

        test("credentials require matching system, code, version and coverage throughout the time window") {
            with(ClinicVisit()) {
                shouldThrow<IllegalArgumentException> { book(needed.copy(system = null)) }
                shouldThrow<IllegalArgumentException> { book(needed.copy(system = Namespace("urn:example:other"))) }
                shouldThrow<IllegalArgumentException> { book(needed.copy(version = "2")) }
                shouldThrow<IllegalArgumentException> { book(needed.copy(code = Code("other"))) }
                doctor = clinician(ClinicalPeriod(end = ClinicalTime.At(start.plusMinutes(10))))
                rejected()
            }
        }

        test("a timestamp in yesterday's offset still covers the full visit in Seoul") {
            with(ClinicVisit()) {
                val until = ClinicalTime.At(OffsetDateTime.parse("2026-03-15T20:30:00-04:00"))
                val period = ClinicalPeriod(end = until)
                doctor = clinician(period)
                role = PractitionerRole(role.id, doctor.id, unit.id, role.roles, period = period)
                book().on shouldBe start.toLocalDate()
            }
        }

        test("closures, unavailable rooms and abstract locations are excluded") {
            val closed = CareAvailability(closures = immutableListOf(ServiceClosure(visit, "Closed")))
            ClinicVisit().apply { role.changeAvailability(closed, action) }.rejected()
            ClinicVisit().apply { service.changeAvailability(closed, action) }.rejected()
            ClinicVisit()
                .apply { room = Location(room.id, "Room", LocationStatus.ACTIVE, availability = closed) }
                .rejected()
            ClinicVisit()
                .apply { room = Location(room.id, "Room", LocationStatus.ACTIVE, mode = LocationMode.KIND) }
                .rejected()
            ClinicVisit().apply { room = Location(room.id, "Room", LocationStatus.SUSPENDED) }.rejected()
        }

        test("mismatched schedule actor, slot, location, provider or planning horizon fails before reservation") {
            ClinicVisit()
                .apply {
                    val other = Practitioner(PractitionerId("other"))
                    schedule = AppointmentSchedule(schedule.id, immutableListOf(other.reference()))
                }.rejected()
            ClinicVisit()
                .apply { slot = Slot(slot.id, AppointmentScheduleId("other"), visit, SlotStatus.FREE) }
                .rejected()
            ClinicVisit().apply { room = Location(LocationId("other"), "Room", LocationStatus.ACTIVE) }.rejected()
            ClinicVisit()
                .apply { service = HealthcareService(service.id, "Clinic", OrganizationId("outside")) }
                .rejected()
            ClinicVisit()
                .apply {
                    val horizon = ClinicalPeriod(end = ClinicalTime.At(start.plusMinutes(1)))
                    schedule = AppointmentSchedule(schedule.id, schedule.actors, planningHorizon = horizon)
                }.rejected()
        }

        test("the room and clinic participants must match and cannot decline the visit") {
            with(ClinicVisit()) {
                val staff = AppointmentParticipant(role.reference(), ParticipationStatus.ACCEPTED)
                val wrongRoom = Location(LocationId("other"), "Office", LocationStatus.ACTIVE)
                val invalid =
                    listOf(
                        AppointmentParticipant(room.reference(), ParticipationStatus.DECLINED),
                        AppointmentParticipant(service.reference(), ParticipationStatus.DECLINED),
                        AppointmentParticipant(wrongRoom.reference(), ParticipationStatus.ACCEPTED),
                    )
                for (participant in invalid) {
                    request =
                        Appointment(
                            request.id,
                            request.status,
                            immutableListOf(staff, participant),
                            service = service.id,
                        )
                    rejected()
                }
            }
        }

        test("a clinician who is only informed or has declined cannot take the visit") {
            with(ClinicVisit()) {
                val informed =
                    AppointmentParticipant(
                        role.reference(),
                        ParticipationStatus.ACCEPTED,
                        ParticipantRequirement.INFORMATION_ONLY,
                    )
                request = Appointment(request.id, request.status, immutableListOf(informed), service = service.id)
                rejected()
                val accepted = AppointmentParticipant(role.reference(), ParticipationStatus.ACCEPTED)
                val declined = AppointmentParticipant(doctor.reference(), ParticipationStatus.DECLINED)
                request =
                    Appointment(
                        request.id,
                        request.status,
                        immutableListOf(accepted, declined),
                        service = service.id,
                    )
                rejected()
            }
        }

        test("pairwise matches between service, schedule and slot do not imply one common visit type") {
            with(ClinicVisit()) {
                val a = CodeableConcept(text = "A")
                val b = CodeableConcept(text = "B")
                val c = CodeableConcept(text = "C")
                service = HealthcareService(service.id, "Clinic", unit.id, types = immutableListOf(a, b))
                schedule = AppointmentSchedule(schedule.id, schedule.actors, serviceTypes = immutableListOf(b, c))
                slot = Slot(slot.id, schedule.id, visit, SlotStatus.FREE, immutableListOf(a, c))
                rejected()
                slot = Slot(slot.id, schedule.id, visit, SlotStatus.FREE, immutableListOf(c, b))
                book().roleId shouldBe role.id
            }
        }

        test("a busy or overbooked slot never leaves a partially booked appointment") {
            with(ClinicVisit()) {
                slot = Slot(slot.id, schedule.id, visit, SlotStatus.BUSY)
                shouldThrow<IllegalStateException> { book() }
                slot = Slot(slot.id, schedule.id, visit, SlotStatus.FREE, overbooked = true)
                shouldThrow<IllegalStateException> { book() }
                request.status shouldBe AppointmentStatus.PROPOSED
                request.slotId shouldBe null
                slot.reservedFor shouldBe null
            }
        }
    })
