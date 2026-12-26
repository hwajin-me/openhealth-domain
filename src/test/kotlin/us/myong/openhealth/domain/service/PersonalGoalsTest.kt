package us.myong.openhealth.domain.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.model.ClinicalDate
import us.myong.openhealth.domain.model.ClinicalTime
import us.myong.openhealth.domain.model.Code
import us.myong.openhealth.domain.model.CodeableConcept
import us.myong.openhealth.domain.model.Coding
import us.myong.openhealth.domain.model.DeviceId
import us.myong.openhealth.domain.model.Goal
import us.myong.openhealth.domain.model.GoalActivity
import us.myong.openhealth.domain.model.GoalFrequency
import us.myong.openhealth.domain.model.GoalId
import us.myong.openhealth.domain.model.GoalInterval
import us.myong.openhealth.domain.model.GoalStatus
import us.myong.openhealth.domain.model.GoalTarget
import us.myong.openhealth.domain.model.GoalTrend
import us.myong.openhealth.domain.model.ImmutableList
import us.myong.openhealth.domain.model.MeasurementSource
import us.myong.openhealth.domain.model.MeasurementUnit
import us.myong.openhealth.domain.model.Namespace
import us.myong.openhealth.domain.model.NutritionIntake
import us.myong.openhealth.domain.model.NutritionIntakeId
import us.myong.openhealth.domain.model.Observation
import us.myong.openhealth.domain.model.ObservationComponent
import us.myong.openhealth.domain.model.ObservationId
import us.myong.openhealth.domain.model.ObservationResult
import us.myong.openhealth.domain.model.ObservationStatus
import us.myong.openhealth.domain.model.PersonalProvider
import us.myong.openhealth.domain.model.Quantity
import us.myong.openhealth.domain.model.QuantityComparator
import us.myong.openhealth.domain.model.TargetValue
import us.myong.openhealth.domain.model.WorkoutSession
import us.myong.openhealth.domain.model.WorkoutSessionId
import us.myong.openhealth.domain.model.immutableListOf
import us.myong.openhealth.domain.model.personalProfile
import java.math.BigDecimal
import java.time.OffsetDateTime

class PersonalGoalsTest :
    FunSpec({
        val profile = personalProfile()
        val patient = profile.subject().patientId
        val other = personalProfile("other")
        val term = CodeableConcept(text = "Synthetic weight")
        val kg = MeasurementUnit("kg")
        val monday = OffsetDateTime.parse("2026-03-16T00:10:00+09:00")
        val day = monday.toLocalDate()

        fun kg(value: String) = Quantity(BigDecimal(value), kg)

        fun goal(target: GoalTarget) = Goal(GoalId("target"), patient, term, GoalStatus.ACTIVE, immutableListOf(target))

        fun numeric(value: String = "60") = goal(GoalTarget(term, TargetValue.Amount(kg(value))))

        fun reading(
            value: String,
            at: OffsetDateTime = monday,
            amount: Quantity = kg(value),
            status: ObservationStatus = ObservationStatus.FINAL,
        ) = Observation(
            ObservationId("reading-$value-$at"),
            patient,
            term,
            status,
            ObservationResult.Measured(amount),
            effective = ClinicalTime.At(at),
        )

        fun periodic(
            activity: GoalActivity,
            interval: GoalInterval,
        ) = goal(GoalTarget(term, TargetValue.Count(2), frequency = GoalFrequency(activity, interval)))

        test("decreasing targets use the right direction and issue one achievement only") {
            val goal = numeric()
            val baseline = kg("70")
            val previous = reading("69", monday.minusDays(1))
            val midway = PersonalGoals.numeric(profile, goal, baseline, reading("65"), previous)
            midway.trend shouldBe GoalTrend.IMPROVING
            midway.percentage shouldBe BigDecimal("50.0")
            midway.date shouldBe day
            shouldThrow<IllegalArgumentException> { goal.recognize(profile, midway, term) }
            val reached = PersonalGoals.numeric(profile, goal, baseline, reading("59"), previous)
            reached.percentage shouldBe BigDecimal("100")
            shouldThrow<IllegalArgumentException> { goal.recognize(other, reached, term) }
            val event = checkNotNull(goal.recognize(profile, reached, term))
            event.aggregateId shouldBe goal.id
            event.progress shouldBe reached
            goal.status shouldBe GoalStatus.COMPLETED
            goal.recognize(profile, reached, term) shouldBe null
            goal.pendingEvents.size shouldBe 1
        }

        test("rounding, a zero-width target and regression cannot produce a false achievement") {
            val goal = numeric()
            val almost = PersonalGoals.numeric(profile, goal, kg("50"), reading("59.9999"))
            almost.percentage.compareTo(BigDecimal(100)) shouldBe 0
            almost.reached shouldBe false
            shouldThrow<IllegalArgumentException> { goal.recognize(profile, almost, term) }
            val earlier = reading("55", monday.minusDays(1))
            val worse = PersonalGoals.numeric(profile, goal, kg("50"), reading("49"), earlier)
            worse.percentage shouldBe BigDecimal.ZERO
            worse.trend shouldBe GoalTrend.DECLINING
            PersonalGoals.numeric(profile, goal, kg("60"), reading("60.00")).reached shouldBe true
            PersonalGoals.numeric(profile, goal, kg("60"), reading("61")).reached shouldBe false
            PersonalGoals.numeric(profile, goal, kg("60"), reading("58"), earlier).trend shouldBe GoalTrend.IMPROVING
            PersonalGoals.numeric(profile, goal, kg("60"), reading("52"), earlier).trend shouldBe GoalTrend.DECLINING
            PersonalGoals.numeric(profile, goal, kg("50"), reading("55"), earlier).trend shouldBe GoalTrend.STABLE
        }

        test("readings require the correct chart, measure, precision, status, chronology and compatible units") {
            val goal = numeric()
            val base = kg("70")
            val read = reading("64")
            shouldThrow<IllegalArgumentException> { PersonalGoals.numeric(other, goal, base, read) }
            shouldThrow<IllegalArgumentException> {
                PersonalGoals.numeric(profile, goal, base.copy(unit = MeasurementUnit("lb")), read)
            }
            shouldThrow<IllegalArgumentException> {
                val approx = reading("64", amount = kg("64").copy(comparator = QuantityComparator.LESS_THAN))
                PersonalGoals.numeric(profile, goal, base, approx)
            }
            shouldThrow<IllegalArgumentException> {
                PersonalGoals.numeric(profile, goal, base, reading("64", status = ObservationStatus.PRELIMINARY))
            }
            shouldThrow<IllegalArgumentException> { PersonalGoals.numeric(profile, goal, base, read, reading("65")) }
            val partial =
                Observation(
                    ObservationId("partial"),
                    patient,
                    term,
                    ObservationStatus.FINAL,
                    read.result,
                    effective = ClinicalTime.On(ClinicalDate(2026, 3)),
                )
            shouldThrow<IllegalArgumentException> { PersonalGoals.numeric(profile, goal, base, partial) }
            val undated = Observation(ObservationId("undated"), patient, term, ObservationStatus.FINAL, read.result)
            shouldThrow<IllegalArgumentException> { PersonalGoals.numeric(profile, goal, base, undated) }
            val wrongGoal = goal(GoalTarget(CodeableConcept(text = "Other"), TargetValue.Amount(kg("60"))))
            shouldThrow<IllegalArgumentException> { PersonalGoals.numeric(profile, wrongGoal, base, read) }
        }

        test("a workout and its Apple Health copy count once in a Monday-based local week") {
            val goal = periodic(GoalActivity.WORKOUT, GoalInterval.WEEK)
            val source =
                MeasurementSource(
                    PersonalProvider.APPLE_HEALTH.namespace,
                    patient,
                    monday,
                    monday.plusHours(1),
                    sampleId = "workout",
                )
            val original = WorkoutSession(WorkoutSessionId("import"), source, term)
            val duplicate = WorkoutSession(WorkoutSessionId("linked"), source, term)
            val earlier =
                WorkoutSession(
                    WorkoutSessionId("sunday"),
                    source.copy(start = monday.minusDays(1), end = monday.minusHours(23), sampleId = "earlier"),
                    term,
                )
            val records = listOf(original, duplicate, earlier)
            val progress = PersonalGoals.frequency(profile, goal, day, records)
            progress.current shouldBe BigDecimal.ONE
            progress.reached shouldBe false
            val foreign =
                WorkoutSession(WorkoutSessionId("b"), source.copy(patientId = other.subject().patientId), term)
            shouldThrow<IllegalArgumentException> { PersonalGoals.frequency(profile, goal, day, records + foreign) }
        }

        val sampleGoal = periodic(GoalActivity.OBSERVATION, GoalInterval.DAY)
        val source = MeasurementSource(Namespace("urn:example:readings"), patient, monday, sampleId = "reading")
        val measured = ObservationResult.Measured(kg("65"))

        fun sample(
            origin: MeasurementSource,
            code: CodeableConcept = term,
        ) = Observation(
            patientId = patient,
            code = code,
            status = ObservationStatus.FINAL,
            result = measured,
            measurement = origin,
        )

        test("only the target measure counts even when other final observations have the same units") {
            val measure = Coding(Code("metric"), Namespace("urn:example:metric"))
            val concept = CodeableConcept(immutableListOf(measure))
            val target = sampleGoal.targets.single().copy(measure = concept)
            val match = sample(source, CodeableConcept(immutableListOf(measure.copy(display = "Translated"))))
            val otherCode = CodeableConcept(immutableListOf(measure.copy(system = null)))
            val other = sample(source.copy(sampleId = "other"), otherCode)
            val result = PersonalGoals.frequency(profile, goal(target), day, observations = listOf(match, other))
            result.current shouldBe BigDecimal.ONE
            result.reached shouldBe false
        }

        test("re-importing one sample under fresh observation IDs does not complete a goal") {
            val first = sample(source)
            val corrected = sample(source.copy(start = monday.plusMinutes(1)))
            val result = PersonalGoals.frequency(profile, sampleGoal, day, observations = listOf(first, corrected))
            result.current shouldBe BigDecimal.ONE
            result.reached shouldBe false
            shouldThrow<IllegalArgumentException> { sampleGoal.recognize(profile, result, term) }
            sampleGoal.pendingEvents.isEmpty() shouldBe true
        }

        test("timestamp fallback deduplicates within a device and retains distinct devices and manual entries") {
            val anonymous = source.copy(sampleId = null)
            val data = listOf(sample(anonymous), sample(anonymous), sample(anonymous.copy(deviceId = DeviceId())))
            val readings = data + reading("64") + reading("65")
            PersonalGoals.frequency(profile, sampleGoal, day, observations = readings).current shouldBe BigDecimal("4")
        }

        test("provider intervals use the source start day and translations keep one sample identity") {
            val metric = Coding(Code("metric"), Namespace("urn:example:metric"))
            val translated = Coding(Code("alt"), Namespace("urn:example:alternate"))
            val measure = CodeableConcept(immutableListOf(metric, translated))
            val objective = goal(sampleGoal.targets.single().copy(measure = measure))
            val interval = source.copy(end = monday.plusDays(1))
            val records =
                listOf(
                    sample(interval, CodeableConcept(immutableListOf(metric))),
                    sample(interval, CodeableConcept(immutableListOf(translated))),
                )
            PersonalGoals.frequency(profile, objective, day, observations = records).current shouldBe BigDecimal.ONE
            val tomorrow = PersonalGoals.frequency(profile, objective, day.plusDays(1), observations = records)
            tomorrow.current shouldBe BigDecimal.ZERO
        }

        test("missing results and unresolved panels are not measurements but a valued panel counts") {
            val absent = ObservationResult.Absent(CodeableConcept(text = "Not measured"))

            fun panel(
                result: ObservationResult? = null,
                components: List<ObservationComponent> = emptyList(),
                members: List<ObservationId> = emptyList(),
            ) = Observation(
                patientId = patient,
                code = term,
                status = ObservationStatus.FINAL,
                result = result,
                components = ImmutableList(components),
                members = ImmutableList(members),
                effective = ClinicalTime.At(monday),
            )
            val shells = listOf(panel(absent), panel(members = listOf(ObservationId())))
            val empty = panel(components = listOf(ObservationComponent(term, absent)))
            val valued = panel(components = listOf(ObservationComponent(term, measured)))
            val readings = shells + empty + valued
            PersonalGoals.frequency(profile, sampleGoal, day, observations = readings).current shouldBe BigDecimal.ONE
        }

        test("frequency counts ignore future readings, water-only entries and other calendar periods") {
            val meals = periodic(GoalActivity.MEAL, GoalInterval.MONTH)
            val samples = periodic(GoalActivity.OBSERVATION, GoalInterval.DAY)
            val source = MeasurementSource(Namespace("urn:example:food"), patient, monday)
            val drink = NutritionIntake(NutritionIntakeId("d"), source, waterMl = BigDecimal("80"))
            val meal = NutritionIntake(NutritionIntakeId("m"), source, energyKcal = BigDecimal("400"))
            val prev =
                NutritionIntake(
                    NutritionIntakeId("p"),
                    source.copy(start = monday.minusMonths(1)),
                    energyKcal = BigDecimal("500"),
                )
            val progress = PersonalGoals.frequency(profile, meals, day, listOf(drink, meal, prev))
            progress.current shouldBe BigDecimal.ONE
            val first = reading("1")
            val observations = listOf(first, first, reading("2", monday.plusDays(1)), reading("3", monday.plusHours(2)))
            PersonalGoals.frequency(profile, samples, day, observations = observations).reached shouldBe true
            shouldThrow<IllegalArgumentException> {
                GoalTarget(term, TargetValue.Count(0), frequency = GoalFrequency(GoalActivity.MEAL, GoalInterval.WEEK))
            }
        }
    })
