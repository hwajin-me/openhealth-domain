package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset

class PersonalTrackingTest :
    FunSpec({
        val at = OffsetDateTime.parse("2026-03-16T00:15:00+09:00")
        val date = at.toLocalDate()
        val other = personalProfile("b")
        val weight = CodeableConcept(text = "Reported body weight")

        test("check-in is private to a member and weight preserves date-only precision") {
            val profile = personalProfile(linked = false)
            val entry = DailyEntry(mood = 1, energy = 5, sleep = Duration.ZERO, tags = immutableListOf(Code("quiet")))
            val log = DailyCheckIn(DailyCheckInId("day"), profile, date, entry)
            val updated = entry.copy(weightKg = BigDecimal("64.20"))
            shouldThrow<IllegalArgumentException> { log.amend(other, updated) }
            log.entry shouldBe entry
            log.amend(profile, updated)
            shouldThrow<IllegalStateException> { log.weightObservation(profile, ObservationId("w"), weight) }
            profile.linkLocal(Patient(PatientId("self")), personalAction("confirm"))
            val reading = log.weightObservation(profile, ObservationId("w"), weight)
            reading.patientId shouldBe PatientId("self")
            reading.status shouldBe ObservationStatus.PRELIMINARY
            reading.effective shouldBe ClinicalTime.On(ClinicalDate(2026, 3, 16))
            val amount = (reading.result as ObservationResult.Measured).quantity
            amount.unit?.code shouldBe Code("kg")
            amount.value shouldBe BigDecimal("64.20")
            shouldThrow<IllegalArgumentException> { log.weightObservation(other, ObservationId("w"), weight) }
        }

        test("empty entries, out-of-range scales and impossible day lengths are rejected") {
            shouldThrow<IllegalArgumentException> { DailyEntry() }
            shouldThrow<IllegalArgumentException> { DailyEntry(mood = 0) }
            shouldThrow<IllegalArgumentException> { DailyEntry(energy = 6) }
            shouldThrow<IllegalArgumentException> { DailyEntry(weightKg = BigDecimal.ZERO) }
            shouldThrow<IllegalArgumentException> { DailyEntry(sleep = Duration.ofHours(25)) }
            shouldThrow<IllegalArgumentException> { DailyEntry(sleep = Duration.ofMinutes(-1)) }
            shouldThrow<IllegalArgumentException> { DailyEntry(notes = " ") }
            shouldThrow<IllegalArgumentException> {
                DailyEntry(mood = 3, tags = immutableListOf(Code("t"), Code("t")))
            }
        }

        test("check-in streaks count distinct local dates, exclude future dates and expire after a missed day") {
            val profile = personalProfile()
            val logs =
                listOf(1L, -4L, -3L, -5L, -1L, -1L).map {
                    DailyCheckIn(DailyCheckInId("day$it"), profile, date.plusDays(it), DailyEntry(mood = 3))
                }
            val streak = HealthStreak.checkIns(profile, logs, date)
            streak.memberId shouldBe profile.memberId
            streak.longest shouldBe 3
            streak.current shouldBe 1
            streak.lastActive shouldBe date.minusDays(1)
            HealthStreak.checkIns(profile, logs, date.plusDays(3)).current shouldBe 0
            HealthStreak.checkIns(profile, emptyList(), date).lastActive shouldBe null
            shouldThrow<IllegalArgumentException> { HealthStreak.checkIns(other, logs, date) }
        }

        test("a journal can exist before chart linkage and a revision invalidates its AI summary") {
            val profile = personalProfile(linked = false)
            val note = PersonalNote(PersonalNoteId("n"), profile, NoteContent("First entry"), personalTime)
            val patient = PatientId("local")
            val time = personalTime.plusSeconds(1)
            val media = Attachment(Code("application/pdf"), BinaryId("pdf"))

            fun doc(owner: PatientId) =
                DocumentReference(DocumentReferenceId("doc"), DocumentStatus.CURRENT, immutableListOf(media), owner)
            shouldThrow<IllegalStateException> { note.attach(profile, doc(patient), time) }
            profile.linkLocal(Patient(patient), personalAction("link"))
            shouldThrow<IllegalArgumentException> { note.attach(profile, doc(PatientId("foreign")), time) }
            shouldThrow<IllegalArgumentException> { note.revise(other, NoteContent("Changed"), time) }
            shouldThrow<IllegalArgumentException> { note.revise(profile, NoteContent("Changed"), time.minusSeconds(2)) }
            note.version shouldBe 1L
            note.attach(profile, doc(patient), time)
            note.document shouldBe DocumentReferenceId("doc")
            val artifact =
                AIAnalysisArtifact(
                    AIAnalysisArtifactId("artifact"),
                    patient,
                    AIAnalysisJobId("analysis"),
                    AIModel(Code("test"), "summary"),
                    time.plusSeconds(5),
                    Identifier("summary"),
                    immutableListOf(AnalysisEvidence(patient, note.revision)),
                )
            note.linkSummary(profile, artifact)
            note.summary shouldBe artifact.id
            note.revise(profile, NoteContent("New entry", "Title", Code("manual")), time.plusSeconds(1))
            note.version shouldBe 3L
            note.summary shouldBe null
            shouldThrow<IllegalArgumentException> { note.linkSummary(profile, artifact) }
            note.createdAt shouldBe personalTime
            note.content.title shouldBe "Title"
            shouldThrow<IllegalArgumentException> { NoteContent("") }
        }

        test("custom metric keeps the entered unit, stable sample identity and owner after retirement") {
            val profile = personalProfile()
            val unit = MeasurementUnit("cm")
            val metric = PersonalMetric(PersonalMetricId("local"), profile, "Reach", unit)
            val id = ObservationId("reading")
            val value = BigDecimal("12.300")
            shouldThrow<IllegalArgumentException> { metric.measure(other, id, value, at) }
            val reading = metric.measure(profile, id, value, at)
            reading.code.codings.single() shouldBe metric.coding
            reading.result shouldBe ObservationResult.Measured(Quantity(value, unit))
            reading.measurement?.sampleId shouldBe id.value
            reading.effective shouldBe ClinicalTime.At(at)
            val source = checkNotNull(reading.measurement)
            val batch = ImportBatch(ImportBatchId("custom"), source.provider, Identifier("file"))
            batch.classify(reading, metric.coding, "fp").decision shouldBe ImportDecision.NEW
            batch.classify(reading, metric.coding, "fp").decision shouldBe ImportDecision.UNCHANGED
            metric.retire(profile)
            metric.active shouldBe false
            shouldThrow<IllegalStateException> { metric.measure(profile, id, value, at) }
        }

        test("hydration uses the effective target and logs only actual volumes in daily totals") {
            val profile = personalProfile()
            val plan = HydrationPlan(HydrationPlanId("water"), profile)
            plan.defaultContainer shouldBe null
            val cup = WaterContainer(Code("cup"), "Cup", 240)
            val id = NutritionIntakeId("drink")
            shouldThrow<IllegalArgumentException> { plan.drink(profile, id, at) }
            plan.addContainer(profile, cup, true)
            shouldThrow<IllegalArgumentException> { plan.addContainer(profile, cup) }
            shouldThrow<IllegalArgumentException> { plan.drink(other, id, at) }
            shouldThrow<IllegalArgumentException> { plan.drink(profile, id, at, Code("unknown")) }
            shouldThrow<IllegalArgumentException> { plan.drink(profile, id, at, volumeMl = 0) }
            shouldThrow<IllegalArgumentException> { WaterContainer(Code("cup"), "Cup", -1) }
            shouldThrow<IllegalArgumentException> { WaterGoal(date, 0) }
            plan.setGoal(profile, WaterGoal(date.plusDays(1), 1500))
            plan.setGoal(profile, WaterGoal(date, 1200))
            plan.setGoal(profile, WaterGoal(date, 1300))
            plan.goalOn(date.minusDays(1)) shouldBe null
            plan.goalOn(date)?.dailyMl shouldBe 1300
            plan.goalOn(date.plusDays(2))?.dailyMl shouldBe 1500
            plan.goals.size shouldBe 2
            val drink = plan.drink(profile, id, at)
            drink.waterContainer shouldBe cup
            val refill = plan.drink(profile, NutritionIntakeId("next"), at, volumeMl = 80)
            DailyHealthSummary.from(plan.subject.patientId, date, listOf(drink, refill)).waterMl shouldBe
                BigDecimal(320)
        }

        test("fasting tracks elapsed instants across offsets and closes once") {
            val profile = personalProfile()
            val id = FastingSessionId("fast")
            shouldThrow<IllegalArgumentException> { FastingSession(id, profile, at, Duration.ZERO) }
            val session = FastingSession(id, profile, at, Duration.ofHours(8))
            session.targetReached shouldBe null
            shouldThrow<IllegalArgumentException> { session.finish(other, at.plusHours(8)) }
            shouldThrow<IllegalArgumentException> { session.finish(profile, at) }
            session.window shouldBe null
            session.finish(profile, at.plusHours(8).withOffsetSameInstant(ZoneOffset.UTC))
            session.window?.duration shouldBe Duration.ofHours(8)
            session.targetReached shouldBe true
            shouldThrow<IllegalStateException> { session.finish(profile, at.plusHours(9)) }
        }
    })
