package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId

class FacilityDirectoryTest :
    FunSpec({
        val action = personalAction("directory")
        val first = OrganizationId("hospital")
        val second = OrganizationId("department")
        val room = LocationId("room")
        val provider = OrganizationType.HEALTHCARE_PROVIDER.concept()
        val facility =
            FacilityDetails(
                FacilityType.HOSPITAL,
                Identifier("opaque", Namespace("urn:example:ykiho")),
                classification = Coding(Code("local-class"), Namespace("urn:example:classification")),
                physicians = PhysicianCounts(5, general = 1, specialists = 4),
                sourceUpdatedAt = personalTime,
            )

        test("legacy facility codes keep their exact spellings and preserve separate provider classifications") {
            FacilityType.entries.map { it.code } shouldBe
                listOf(
                    "pharmacy",
                    "dental",
                    "oriental_medicine",
                    "hospital",
                    "clinic",
                    "testing_facility",
                )
            FacilityType.entries.forEach { FacilityType.from(it.code) shouldBe it }
            FacilityType.from("local-class") shouldBe null
            facility.classification?.code shouldBe Code("local-class")
            facility.physicians?.koreanMedicine shouldBe null
            PhysicianCounts(total = 0).total shouldBe 0
            shouldThrow<IllegalArgumentException> { PhysicianCounts() }
            shouldThrow<IllegalArgumentException> { PhysicianCounts(general = -1) }
            shouldThrow<IllegalArgumentException> { PhysicianCounts(total = 1, specialists = 2) }
        }

        test("hospital refresh rejects stale imports and a provider ID from another facility") {
            val hospital = Organization(first, "Hospital", types = immutableListOf(provider), facility = facility)
            val imported =
                action.copy(
                    actorType = ActorType.CONNECTOR,
                    source = RecordSource.PROVIDER_IMPORT,
                    sourceRef = Identifier("source"),
                )
            val next = facility.copy(physicians = PhysicianCounts(6), sourceUpdatedAt = personalTime.plusSeconds(1))
            shouldThrow<IllegalArgumentException> {
                hospital.updateFacility(
                    next.copy(ykiho = Identifier("other")),
                    imported,
                )
            }
            shouldThrow<IllegalArgumentException> {
                hospital.updateFacility(
                    next.copy(sourceUpdatedAt = personalTime),
                    imported,
                )
            }
            shouldThrow<IllegalArgumentException> {
                hospital.updateFacility(
                    next,
                    imported.copy(source = RecordSource.MANUAL),
                )
            }
            hospital.facility shouldBe facility
            hospital.pendingEvents.size shouldBe 0
            hospital.updateFacility(next, imported)
            hospital.updateFacility(next, imported)
            hospital.facility shouldBe next
            (hospital.pendingEvents.single() as FacilityDetailsChanged).context shouldBe imported
            hospital.setActive(false, action)
            shouldThrow<IllegalStateException> { hospital.updateFacility(facility, action) }
            hospital.setActive(true, action)
            hospital.updateFacility(facility, action)
            hospital.facility shouldBe facility
        }

        test("a department moves only along a complete acyclic path to an active root") {
            val hospital = Organization(first, "Hospital", aliases = immutableListOf("Main"))
            val dept = Organization(second, "Unit", parent = first)
            val team = Organization(OrganizationId("team"), "Team")
            shouldThrow<IllegalArgumentException> { team.moveUnder(listOf(dept), action) }
            shouldThrow<IllegalArgumentException> { team.moveUnder(listOf(hospital, dept), action) }
            team.moveUnder(listOf(dept, hospital), action)
            team.parent shouldBe second
            (team.pendingEvents.single() as OrganizationMoved).newParent shouldBe second
            shouldThrow<IllegalArgumentException> { hospital.moveUnder(listOf(team, dept, hospital), action) }
            shouldThrow<IllegalArgumentException> { dept.moveUnder(listOf(team, dept, hospital), action) }
            team.moveUnder(emptyList(), action)
            team.parent shouldBe null
            hospital.setActive(false, action)
            shouldThrow<IllegalArgumentException> { team.moveUnder(listOf(hospital), action) }
            shouldThrow<IllegalArgumentException> { Organization(first, "Name", aliases = immutableListOf(" ")) }
        }

        test("affiliations honor the relationship period and do not infer a role from a different code system") {
            val time = ClinicalTime.On(ClinicalDate(2026, 3))
            val affiliation =
                OrganizationAffiliation(
                    OrganizationAffiliationId("agreement"),
                    first,
                    second,
                    immutableListOf(AffiliationRole.PROVIDER.concept()),
                    networks = immutableListOf(OrganizationId("network")),
                    period = ClinicalPeriod(time, time),
                )
            val day = time.date.earliest
            affiliation.isCurrentOn(day) shouldBe true
            affiliation.isCurrentOn(day.plusMonths(1)) shouldBe false
            affiliation.hasRole(AffiliationRole.PROVIDER) shouldBe true
            affiliation.hasRole(AffiliationRole.PAYER) shouldBe false
            affiliation.setActive(false, action)
            affiliation.isCurrentOn(day) shouldBe false
            val local = CodeableConcept(immutableListOf(Coding(Code("doctor"), Namespace("urn:example:local"))))
            val role = PractitionerRole(PractitionerRoleId("r"), PractitionerId("p"), first, immutableListOf(local))
            role.isDoctor shouldBe false
            role.roles.single() shouldBe local
        }

        test("physical location, generic location mode and temporary closure are distinct") {
            shouldThrow<IllegalArgumentException> { Coordinates(90.1, 0.0) }
            shouldThrow<IllegalArgumentException> { Coordinates(0.0, -180.1) }
            shouldThrow<IllegalArgumentException> { Coordinates(Double.NaN, 0.0) }
            val location =
                Location(
                    room,
                    "Room",
                    LocationStatus.ACTIVE,
                    position = Coordinates(90.0, -180.0),
                    mode = LocationMode.INSTANCE,
                    physicalType = LocationPhysicalType.ROOM.concept(),
                )
            location.physicalKind shouldBe LocationPhysicalType.ROOM
            val other = Location(LocationId("local"), "Other", physicalType = CodeableConcept(text = "Local"))
            other.physicalKind shouldBe null
            location.changeStatus(LocationStatus.SUSPENDED, action)
            location.changeStatus(LocationStatus.SUSPENDED, action)
            (location.pendingEvents.single() as LocationStatusChanged).status shouldBe LocationStatus.SUSPENDED
            shouldThrow<IllegalArgumentException> {
                location.changeStatus(LocationStatus.ACTIVE, action.copy(actorType = ActorType.SYSTEM))
            }
        }

        test("availability uses facility time and the whole interval with contiguous hours, gaps and exceptions") {
            val zone = ZoneId.of("Asia/Seoul")
            val start = OffsetDateTime.parse("2026-03-16T00:00:00Z")
            val monday = immutableListOf(DayOfWeek.MONDAY)
            val window = TimeWindow(start, start.plusHours(2))
            val early = OpeningHours(monday, LocalTime.of(9, 0), LocalTime.of(10, 0))
            val late = OpeningHours(monday, LocalTime.of(10, 0), LocalTime.of(11, 0))
            val hours = CareAvailability(immutableListOf(late, early))
            hours.during(window, zone) shouldBe AvailabilityStatus.OPEN
            hours.during(window, ZoneId.of("UTC")) shouldBe AvailabilityStatus.CLOSED
            hours
                .copy(hours = immutableListOf(early, late.copy(opens = LocalTime.of(10, 1))))
                .during(window, zone) shouldBe AvailabilityStatus.CLOSED
            val exception = ServiceClosure(TimeWindow(window.end, window.end.plusMinutes(1)), "Break")
            val calendar = hours.copy(closures = immutableListOf(exception))
            calendar.during(window, zone) shouldBe AvailabilityStatus.OPEN
            calendar.during(TimeWindow(start, window.end.plusSeconds(1)), zone) shouldBe AvailabilityStatus.CLOSED
            CareAvailability().during(window, zone) shouldBe AvailabilityStatus.UNSPECIFIED
            shouldThrow<IllegalArgumentException> { hours.copy(allDay = monday) }
        }

        test("round-the-clock hours follow local midnight even on a daylight saving day") {
            val zone = ZoneId.of("America/New_York")
            val start = OffsetDateTime.parse("2026-03-08T00:00:00-05:00")
            val end = OffsetDateTime.parse("2026-03-09T00:00:00-04:00")
            val open = CareAvailability(allDay = immutableListOf(DayOfWeek.SUNDAY))
            open.during(TimeWindow(start, end), zone) shouldBe AvailabilityStatus.OPEN
            open.during(TimeWindow(start, end.plusSeconds(1)), zone) shouldBe AvailabilityStatus.CLOSED
            val everyDay = CareAvailability(allDay = ImmutableList(DayOfWeek.entries))
            everyDay.during(TimeWindow(start, end.plusDays(10)), zone) shouldBe AvailabilityStatus.OPEN
        }

        test("appointment actor kinds and participation requirements retain all three R4 choices") {
            val actor = RecordLink(Practitioner::class, PractitionerId("p"))
            val status = ParticipationStatus.ACCEPTED
            for (requirement in ParticipantRequirement.entries) {
                AppointmentParticipant(actor, status, requirement).requirement shouldBe requirement
            }
            AppointmentParticipant(actor, status).requirement shouldBe null
            val facilityLink = RecordLink(Organization::class, first)
            shouldThrow<IllegalArgumentException> { AppointmentParticipant(facilityLink, status) }
            shouldThrow<IllegalArgumentException> {
                AppointmentSchedule(AppointmentScheduleId("s"), immutableListOf(facilityLink))
            }
            shouldThrow<IllegalArgumentException> {
                AppointmentResponse(AppointmentResponseId("r"), AppointmentId("a"), facilityLink, status)
            }
        }
    })
