package us.myong.openhealth.domain.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.model.ClinicalTime
import us.myong.openhealth.domain.model.CodeableConcept
import us.myong.openhealth.domain.model.Goal
import us.myong.openhealth.domain.model.GoalActivity
import us.myong.openhealth.domain.model.GoalFrequency
import us.myong.openhealth.domain.model.GoalInterval
import us.myong.openhealth.domain.model.GoalStatus
import us.myong.openhealth.domain.model.GoalTarget
import us.myong.openhealth.domain.model.MeasurementSource
import us.myong.openhealth.domain.model.NutritionIntake
import us.myong.openhealth.domain.model.NutritionIntakeId
import us.myong.openhealth.domain.model.Observation
import us.myong.openhealth.domain.model.ObservationId
import us.myong.openhealth.domain.model.ObservationResult
import us.myong.openhealth.domain.model.ObservationStatus
import us.myong.openhealth.domain.model.PersonalProvider
import us.myong.openhealth.domain.model.TargetValue
import us.myong.openhealth.domain.model.WorkoutSession
import us.myong.openhealth.domain.model.WorkoutSessionId
import us.myong.openhealth.domain.model.immutableListOf
import us.myong.openhealth.domain.model.personalProfile
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.time.ZoneOffset

class GoalReconciliationTest :
    FunSpec({
        val profile = personalProfile()
        val patient = profile.subject().patientId
        val measure = CodeableConcept(text = "Synthetic count")
        val start = OffsetDateTime.parse("2026-03-16T00:10:00+09:00")
        val day = start.toLocalDate()
        val source = MeasurementSource(PersonalProvider.APPLE_HEALTH.namespace, patient, start, sampleId = "X")
        val moved = source.copy(start = start.withOffsetSameInstant(ZoneOffset.UTC))

        fun goal(
            activity: GoalActivity,
            period: GoalInterval = GoalInterval.DAY,
        ): Goal {
            val target = GoalTarget(measure, TargetValue.Count(2), frequency = GoalFrequency(activity, period))
            return Goal(
                patientId = patient,
                description = measure,
                status = GoalStatus.ACTIVE,
                targets = immutableListOf(target),
            )
        }

        fun reading(
            id: String,
            sample: MeasurementSource = source,
            status: ObservationStatus = ObservationStatus.FINAL,
        ) = Observation(
            ObservationId(id),
            patient,
            measure,
            status,
            ObservationResult.Count(1),
            measurement = sample,
        )

        fun meal(
            id: String,
            sample: MeasurementSource,
        ) = NutritionIntake(NutritionIntakeId(id), sample, energyKcal = BigDecimal.TEN)

        fun workout(
            id: String,
            sample: MeasurementSource,
        ) = WorkoutSession(WorkoutSessionId(id), sample.copy(end = sample.start.plusMinutes(1)), measure)

        val other = source.copy(sampleId = "Y")
        val a = reading("A")
        val b = reading("B")
        val c = reading("A", other)

        test("all six orders of contradictory observation IDs require reconciliation before completion") {
            val objective = goal(GoalActivity.OBSERVATION)
            val orders =
                listOf(
                    listOf(a, b, c),
                    listOf(a, c, b),
                    listOf(b, a, c),
                    listOf(b, c, a),
                    listOf(c, a, b),
                    listOf(c, b, a),
                )
            for (order in orders) {
                shouldThrow<IllegalArgumentException> {
                    PersonalGoals.frequency(profile, objective, day, observations = order)
                }
                objective.status shouldBe GoalStatus.ACTIVE
                objective.pendingEvents.isEmpty() shouldBe true
            }
        }

        test("a final and an invalidated snapshot cannot be silently counted together") {
            val objective = goal(GoalActivity.OBSERVATION)
            for (id in listOf("A", "B")) {
                val invalid = reading(id, status = ObservationStatus.ENTERED_IN_ERROR)
                for (order in listOf(listOf(a, invalid), listOf(invalid, a))) {
                    shouldThrow<IllegalArgumentException> {
                        PersonalGoals.frequency(profile, objective, day, observations = order)
                    }
                }
            }
        }

        test("a timezone correction of one observation cannot complete two calendar days") {
            val objective = goal(GoalActivity.OBSERVATION)
            val samples = listOf(a, reading("B", moved))
            for (date in listOf(day, day.minusDays(1))) {
                for (order in listOf(samples, samples.reversed())) {
                    shouldThrow<IllegalArgumentException> {
                        PersonalGoals.frequency(profile, objective, date, observations = order)
                    }
                }
            }
            val outside = PersonalGoals.frequency(profile, objective, day.plusDays(1), observations = samples)
            outside.current shouldBe BigDecimal.ZERO
        }

        test("meal and workout order cannot select which source belongs to one ID") {
            val meals = listOf(meal("A", source), meal("A", other), meal("B", source))
            val workouts = listOf(workout("A", source), workout("A", other), workout("B", source))
            for ((kind, items) in listOf(GoalActivity.MEAL to meals, GoalActivity.WORKOUT to workouts)) {
                for (order in listOf(items, items.reversed())) {
                    shouldThrow<IllegalArgumentException> { PersonalGoals.frequency(profile, goal(kind), day, order) }
                }
            }
        }

        test("meal and workout corrections cannot straddle a day or a Monday-based week") {
            val meals = listOf(meal("A", source), meal("B", moved))
            val workouts = listOf(workout("A", source), workout("B", moved))
            for ((kind, items) in listOf(GoalActivity.MEAL to meals, GoalActivity.WORKOUT to workouts)) {
                for (period in listOf(GoalInterval.DAY, GoalInterval.WEEK)) {
                    for (date in listOf(day, day.minusDays(1))) {
                        shouldThrow<IllegalArgumentException> {
                            PersonalGoals.frequency(profile, goal(kind, period), date, items)
                        }
                    }
                }
            }
        }

        test("same-day corrections collapse once while distinct provider samples remain eligible") {
            val objective = goal(GoalActivity.OBSERVATION)
            val replay = reading("B", source.copy(start = start.plusMinutes(1)))
            val distinct = reading("C", other)
            for (order in listOf(listOf(a, replay, distinct), listOf(distinct, replay, a))) {
                val result = PersonalGoals.frequency(profile, objective, day, observations = order)
                result.current shouldBe BigDecimal("2")
                result.reached shouldBe true
            }
        }

        test("a manual entry can repeat by ID on one day but cannot move to two dates") {
            fun manual(time: OffsetDateTime) =
                Observation(
                    ObservationId("manual"),
                    patient,
                    measure,
                    ObservationStatus.FINAL,
                    ObservationResult.Count(1),
                    effective = ClinicalTime.At(time),
                )

            val objective = goal(GoalActivity.OBSERVATION)
            val stable = listOf(manual(start), manual(start.plusMinutes(2)))
            PersonalGoals.frequency(profile, objective, day, observations = stable).current shouldBe BigDecimal.ONE
            val conflicting = stable + manual(start.minusDays(1))
            shouldThrow<IllegalArgumentException> {
                PersonalGoals.frequency(profile, objective, day, observations = conflicting)
            }
        }

        test("unrelated historical conflicts cannot block a later daily goal") {
            val objective = goal(GoalActivity.OBSERVATION)
            val next = reading("N", source.copy(start = start.plusDays(1), sampleId = "new"))
            val records = listOf(a, b, c, reading("A", moved), next)
            for (order in listOf(records, records.reversed())) {
                val result = PersonalGoals.frequency(profile, objective, day.plusDays(1), observations = order)
                result.current shouldBe BigDecimal.ONE
            }
        }

        test("a single corrected observation can be used after reconciliation") {
            val objective = goal(GoalActivity.OBSERVATION)
            val corrected = reading("A", moved, ObservationStatus.CORRECTED)
            val records = listOf(corrected, reading("D", moved.copy(sampleId = "Z")))
            val today = PersonalGoals.frequency(profile, objective, day, observations = records)
            val yesterday = PersonalGoals.frequency(profile, objective, day.minusDays(1), observations = records)
            today.current shouldBe BigDecimal.ZERO
            yesterday.reached shouldBe true
            objective.recognize(profile, yesterday, measure)
            objective.recognize(profile, yesterday, measure) shouldBe null
            objective.pendingEvents.size shouldBe 1
        }
    })
