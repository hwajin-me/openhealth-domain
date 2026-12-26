package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.Currency

class ClinicalAdministrationTest :
    FunSpec({

        val patient = PatientId("p1")
        val person = RecordLink(Patient::class, patient)
        val reason = CodeableConcept(text = "Rescheduled")
        val start = OffsetDateTime.parse("2026-06-01T09:00:00+09:00")
        val end = start.plusHours(1)
        val window = TimeWindow(start, end)
        val participant = AppointmentParticipant(person, ParticipationStatus.ACCEPTED)

        fun appointment(id: String) =
            Appointment(AppointmentId(id), AppointmentStatus.PROPOSED, immutableListOf(participant))

        test("the queue rejects duplicate arrivals and keeps called and departed visits distinct") {
            val queue = VisitQueue(VisitQueueId("q"), HealthcareServiceId("svc"), LocationId("clinic"))
            val visit = Encounter(EncounterId("enc"), patient, Coding(Code("test")))
            shouldThrow<IllegalArgumentException> { queue.checkIn(visit, start) }
            visit.arrive()
            queue.checkIn(visit, start)
            shouldThrow<IllegalStateException> { queue.checkIn(visit, start) }
            val role = PractitionerRoleId("duty")
            shouldThrow<IllegalArgumentException> { queue.call(visit.id, role, start.minusHours(1)) }
            queue.entries.single().status shouldBe QueueStatus.WAITING
            queue.call(visit.id, role, end)
            queue.markSeen(visit.id)
            shouldThrow<IllegalStateException> { queue.leave(visit.id) }
        }

        test("a waiting patient may leave once before consultation") {
            val queue = VisitQueue(VisitQueueId("q"), HealthcareServiceId("svc"), LocationId("clinic"))
            val visit = Encounter(EncounterId("enc"), patient, Coding(Code("test")))
            visit.arrive()
            queue.checkIn(visit, start)
            queue.leave(visit.id)
            queue.entries.single().status shouldBe QueueStatus.LEFT
            shouldThrow<IllegalStateException> { queue.call(visit.id, PractitionerRoleId("r"), end) }
        }

        test("a failed bed transfer leaves both stays intact and beds cannot be reused retroactively") {
            val a = LocationId("bed-a")
            val b = LocationId("bed-b")
            val board = BedBoard(BedBoardId("ward"), OrganizationId("hospital"), immutableListOf(a, b))

            fun encounter(n: String) =
                Encounter(
                    EncounterId(n),
                    PatientId(n),
                    Coding(Code("inpatient")),
                    EncounterStatus.IN_PROGRESS,
                )
            val first = board.admit(InpatientStayId("one"), encounter("p"), a, start)
            val second = board.admit(InpatientStayId("two"), encounter("q"), b, start)
            shouldThrow<IllegalStateException> { board.transfer(first, b, end) }
            board.occupant(a)?.stayId shouldBe first.id
            board.occupant(b)?.stayId shouldBe second.id
            board.discharge(second, end, reason)
            shouldThrow<IllegalArgumentException> { board.transfer(first, b, end.minusMinutes(10)) }
            board.transfer(first, b, end)
            board.occupant(a) shouldBe null
            board.occupant(b)?.stayId shouldBe first.id
            shouldThrow<IllegalStateException> { board.discharge(second, end.plusMinutes(10), reason) }
        }

        test("a reservation can only be released by its owner") {
            val slot = Slot(SlotId("s1"), AppointmentScheduleId("clinic"), window, SlotStatus.FREE)
            val first = appointment("a")
            val second = appointment("b")
            first.book(slot)
            shouldThrow<IllegalStateException> { second.book(slot) }
            second.status shouldBe AppointmentStatus.PROPOSED
            slot.reservedFor shouldBe first.id
            val stale =
                Appointment(
                    second.id,
                    AppointmentStatus.BOOKED,
                    immutableListOf(participant),
                    window,
                    slot.id,
                )
            shouldThrow<IllegalStateException> { stale.cancel(slot, reason) }
            slot.status shouldBe SlotStatus.BUSY
            first.cancel(slot, reason)
            first.cancellationReason shouldBe reason
            slot.status shouldBe SlotStatus.FREE
            second.book(slot)
            second.checkIn()
            second.fulfill()
            shouldThrow<IllegalStateException> { second.cancel(slot, reason) }
            window.overlaps(TimeWindow(end, end.plusHours(1))) shouldBe false
            shouldThrow<IllegalArgumentException> { TimeWindow(end, start) }
        }

        test("arrival, episode membership and cancellation respect patient and encounter state") {
            val visit = Encounter(EncounterId("v1"), patient, Coding(Code("test")))
            visit.arrive()
            visit.start(ClinicalTime.At(start))
            val episode = EpisodeOfCare(EpisodeOfCareId("e"), patient, EpisodeStatus.ACTIVE)
            episode.include(visit)
            episode.include(visit)
            episode.visits.single() shouldBe visit.id
            shouldThrow<IllegalArgumentException> {
                episode.include(Encounter(EncounterId("v2"), PatientId("p2"), visit.classification))
            }
            visit.cancel(reason)
            visit.cancellationReason shouldBe reason
            episode.finish()
            shouldThrow<IllegalStateException> { episode.include(visit) }
        }

        test("transfers preserve every bed assignment and allow only one discharge") {
            val stay = InpatientStay(InpatientStayId("admit"), EncounterId("e1"), patient, LocationId("b1"), start)
            shouldThrow<IllegalArgumentException> { stay.transfer(LocationId("b2"), start.minusMinutes(1)) }
            stay.assignments.single().until shouldBe null
            stay.transfer(LocationId("b2"), end)
            stay.assignments.first().until shouldBe stay.assignments.last().from
            stay.discharge(end.plusDays(1), reason)
            stay.discharge?.whenDischarged shouldBe end.plusDays(1)
            val ended = stay.pendingEvents.single() as StayEnded
            ended.aggregateId shouldBe stay.id
            ended.discharge shouldBe stay.discharge
            stay.assignments.last().until shouldBe end.plusDays(1)
            shouldThrow<IllegalStateException> { stay.discharge(end.plusDays(2), reason) }
            shouldThrow<IllegalStateException> { stay.transfer(LocationId("b3"), end.plusDays(2)) }
        }

        test("task ownership and terminal outcomes cannot be overwritten") {
            val task = Task(TaskId("task"), RequestIntent.ORDER, TaskStatus.REQUESTED, reason, patient)
            shouldThrow<IllegalStateException> { task.start() }
            task.accept(person)
            task.start()
            task.complete(immutableListOf(RecordLink(Referral::class, ReferralId("r"))))
            task.status shouldBe TaskStatus.COMPLETED
            shouldThrow<IllegalStateException> { task.fail(reason) }
        }

        test("a failed task retains its reason and cannot publish outputs") {
            val task = Task(TaskId("failed"), TaskIntent.ORDER, TaskStatus.REQUESTED, reason, patient)
            task.accept(person)
            task.start()
            task.fail(reason)
            task.reason shouldBe reason
            task.status shouldBe TaskStatus.FAILED
            shouldThrow<IllegalStateException> { task.complete(immutableListOf()) }
        }

        test("an invoice rejects currency and charge collisions, and settles once at its gross amount") {
            val won = Currency.getInstance("KRW")
            val charge = InvoiceLine(ChargeItemId("c1"), Money(BigDecimal.TEN, won), Money(BigDecimal.ONE, won))

            fun invoice(second: InvoiceLine) =
                Invoice(
                    InvoiceId("i"),
                    InvoiceStatus.DRAFT,
                    patient,
                    AccountId("acct"),
                    immutableListOf(charge, second),
                )
            shouldThrow<IllegalArgumentException> { invoice(charge) }
            shouldThrow<IllegalArgumentException> {
                invoice(InvoiceLine(ChargeItemId("c2"), Money(BigDecimal.ONE, Currency.getInstance("USD"))))
            }
            val bill = invoice(charge.copy(chargeId = ChargeItemId("c2")))
            bill.totalNet.amount shouldBe BigDecimal("20")
            bill.totalGross.amount shouldBe BigDecimal("22")
            bill.issue()
            shouldThrow<IllegalArgumentException> { bill.settle(bill.totalNet) }
            bill.status shouldBe InvoiceStatus.ISSUED
            bill.settle(Money(BigDecimal("22.0"), won))
            shouldThrow<IllegalStateException> { bill.settle(bill.totalGross) }
        }

        test("claim insurance must have one focal policy and unique sequence numbers") {
            val insurance = ClaimInsurance(1, true, CoverageId("coverage"))
            val provider = CareProvider.Individual(PractitionerId("provider"))

            fun claim(vararg policies: ClaimInsurance) =
                Claim(
                    ClaimId("claim"),
                    FinancialStatus.ACTIVE,
                    reason,
                    ClaimUse.CLAIM,
                    patient,
                    ClinicalTime.At(start),
                    provider,
                    reason,
                    immutableListOf(*policies),
                )
            shouldThrow<IllegalArgumentException> { claim(insurance.copy(focal = false)) }
            shouldThrow<IllegalArgumentException> { claim(insurance, insurance.copy(sequence = 2)) }
            shouldThrow<IllegalArgumentException> { claim(insurance, insurance.copy(focal = false)) }
            claim(insurance).insurance.single().coverage shouldBe insurance.coverage
        }
    })
