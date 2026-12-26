package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset

class HealthRecordTest :
    FunSpec({
        val patient = PatientId("subject")
        val at = OffsetDateTime.parse("2026-04-02T00:30:00+09:00")
        val source = MeasurementSource(Namespace("urn:example:health"), patient, at, deviceId = DeviceId("watch"))
        val term = CodeableConcept(text = "Synthetic measurement")
        val metric = Code("weight")
        val zero = BigDecimal.ZERO
        val one = BigDecimal.ONE

        fun batch(id: String = "batch") = ImportBatch(ImportBatchId(id), source.provider, Identifier(id))

        test("same-day retests stay distinct and the same instant in another offset is a replay") {
            val current = batch()
            val morning = current.classifyMeasurement(source, metric, "first")
            val evening = current.classifyMeasurement(source.copy(start = at.plusHours(3)), metric, "second")
            evening.decision shouldBe ImportDecision.NEW
            (morning.key == evening.key) shouldBe false
            val utc = source.copy(start = at.withOffsetSameInstant(ZoneOffset.UTC))
            current.classifyMeasurement(utc, metric, "first").decision shouldBe ImportDecision.UNCHANGED
            current.classifyMeasurement(source, metric, "changed").decision shouldBe ImportDecision.REVIEW_REQUIRED
            batch("next").classifyMeasurement(source, metric, "changed", morning).decision shouldBe
                ImportDecision.REVIEW_REQUIRED
            val other = source.copy(deviceId = DeviceId("other"))
            current.classifyMeasurement(other, metric, "first").decision shouldBe ImportDecision.NEW
            current.classifyMeasurement(source, Code("bmi"), "first").decision shouldBe ImportDecision.NEW
            current.classifyMeasurement(source.copy(patientId = PatientId("two")), metric, "first").decision shouldBe
                ImportDecision.NEW
        }

        test("stable upstream sample IDs allow corrections but never mask a different device or metric") {
            val tagged = source.copy(sampleId = "a")
            val existing = batch().classifyMeasurement(tagged, metric, "old")
            val corrected = tagged.copy(start = at.plusMinutes(1))
            batch().classifyMeasurement(corrected, metric, "new", existing).decision shouldBe ImportDecision.UPDATED
            shouldThrow<IllegalArgumentException> { batch().classifyMeasurement(tagged, Code("other"), "x", existing) }
            shouldThrow<IllegalArgumentException> { tagged.copy(sampleId = " ") }
            shouldThrow<IllegalArgumentException> { tagged.copy(end = at.minusSeconds(1)) }
        }

        test("equal codes with different systems do not merge and a metric must be supplied by the record") {
            val a = Coding(metric, Namespace("urn:example:a"))
            val b = Coding(metric, Namespace("urn:example:b"))
            val reading =
                Observation(
                    ObservationId("measurement"),
                    patient,
                    CodeableConcept(immutableListOf(a, b)),
                    ObservationStatus.FINAL,
                    ObservationResult.Count(0),
                    measurement = source,
                )
            val imports = batch()
            imports.classify(reading, a, "same").decision shouldBe ImportDecision.NEW
            imports.classify(reading, b, "same").decision shouldBe ImportDecision.NEW
            shouldThrow<IllegalArgumentException> { imports.classify(reading, Coding(Code("other")), "same") }
            source.key(metric).externalId shouldBe at.toInstant().toString()
        }

        test("an ECG alone sets patient-specific collection coverage and retains its local day") {
            val imports = batch()
            val ecg = source.copy(end = at.plusSeconds(30))
            imports.classifyMeasurement(ecg, Code("ecg"), "wave")
            imports.classifyMeasurement(source.copy(patientId = PatientId("other")), metric, "unrelated")
            imports.coverage(patient) shouldBe MeasurementCoverage(at, ecg.end!!, at.toLocalDate(), at.toLocalDate())
            imports.coverage(PatientId("absent")) shouldBe null
            source.localDate shouldBe at.toLocalDate()
            source.timing shouldBe ClinicalTime.At(at)
            ecg.timing shouldBe ClinicalPeriod(ClinicalTime.At(at), ClinicalTime.At(checkNotNull(ecg.end)))
        }

        test("a body composition panel preserves 26 measures and four separate signed targets") {
            val metrics = BodyMetric.entries.map { BodyMeasurement(it, zero) }
            val regional =
                BodyRegion.entries.flatMap { region ->
                    listOf(BodyMetric.FAT_MASS, BodyMetric.SKELETAL_MUSCLE).map { BodyMeasurement(it, one, region) }
                }
            val goals = BodyCompositionTargets(BigDecimal("60"), -one, -one, zero)
            val summary = BodyComposition(BodyCompositionId("body"), source, ImmutableList(metrics + regional), goals)
            val panel =
                summary.panel(ObservationId("panel"), term) { type, region ->
                    CodeableConcept(text = "${type.name} ${region?.name ?: "total"}")
                }
            panel.components.size shouldBe 26
            panel.measurement shouldBe source
            panel.device shouldBe RecordLink(Device::class, DeviceId("watch"))
            panel.effective shouldBe source.timing
            val quantity = (panel.components.first().result as ObservationResult.Measured).quantity
            quantity.value shouldBe zero
            quantity.unit?.code shouldBe Code("kg")
            summary.targets?.weightChangeKg shouldBe -one
            summary.targets?.muscleChangeKg shouldBe zero
            summary.targets?.fatChangeKg shouldBe -one
            summary.targets?.weightKg shouldBe BigDecimal("60")
            panel.confirm()
            val imported = batch().classify(summary, "content")
            imported.key.type shouldBe BodyComposition::class
            imported.measurement shouldBe source
            shouldThrow<IllegalArgumentException> { summary.panel(panel.id, term) { _, _ -> term } }
        }

        test("body composition goals alone never count as a measurement") {
            val goals = BodyCompositionTargets(weightKg = BigDecimal("63"))
            val plan = BodyComposition(BodyCompositionId("plan"), source, immutableListOf(), goals)
            val day = DailyHealthSummary.from(patient, source.localDate, listOf(plan))
            day.bodyMeasurements shouldBe 0
            shouldThrow<IllegalStateException> { plan.panel(ObservationId("panel"), term) { _, _ -> term } }
        }

        test("regional ownership, percentages, amount and duplicate terms are validated before use") {
            val entry = BodyMeasurement(BodyMetric.WEIGHT, one)
            shouldThrow<IllegalArgumentException> { entry.copy(region = BodyRegion.LEFT_ARM) }
            shouldThrow<IllegalArgumentException> { entry.copy(value = -one) }
            shouldThrow<IllegalArgumentException> { BodyMeasurement(BodyMetric.FAT_PERCENT, BigDecimal("101")) }
            shouldThrow<IllegalArgumentException> { BodyMeasurement(BodyMetric.EXTRACELLULAR_WATER_RATIO, one + one) }
            shouldThrow<IllegalArgumentException> { BodyCompositionTargets() }
            shouldThrow<IllegalArgumentException> {
                BodyComposition(BodyCompositionId("m"), source, immutableListOf(entry, entry))
            }
        }

        test("sample frames preserve channel order, exact scaling, missing readings and detection limits") {
            val readings =
                immutableListOf(
                    SampleValue.Reading(BigDecimal("1.25")),
                    SampleValue.Error,
                    SampleValue.BelowLimit,
                    SampleValue.AboveLimit,
                )
            val data = SampledData(Quantity(one), BigDecimal("2.5"), 2, readings, BigDecimal("0.2"))
            data.frameCount shouldBe 2
            data.reading(0, 0) shouldBe SampleValue.Reading(BigDecimal("1.250"))
            data.reading(0, 1) shouldBe SampleValue.Error
            data.reading(1, 0) shouldBe SampleValue.BelowLimit
            data.reading(1, 1) shouldBe SampleValue.AboveLimit
            shouldThrow<IllegalArgumentException> { data.copy(dimensions = 3) }
            shouldThrow<IllegalArgumentException> { data.copy(periodMilliseconds = zero) }
            shouldThrow<IllegalArgumentException> { data.copy(lowerLimit = one, upperLimit = zero) }
            shouldThrow<IllegalArgumentException> { data.reading(2, 0) }
            val ecg =
                Observation(
                    ObservationId("ecg"),
                    patient,
                    term,
                    ObservationStatus.PRELIMINARY,
                    ObservationResult.Sampled(data),
                    measurement = source,
                )
            ecg.confirm()
            ecg.status shouldBe ObservationStatus.FINAL
        }

        test("a night belongs to the wake date and unclassified intervals stay separate from sleep") {
            val night = source.copy(start = at.minusHours(2), end = at.plusHours(3))
            val last = SleepInterval(TimeWindow(at, at.plusHours(2)), SleepStage.REM)
            val first = SleepInterval(TimeWindow(at.minusHours(2), at), SleepStage.CORE)
            val sleep = SleepSession(SleepSessionId("s"), night, immutableListOf(last, first))
            sleep.activityDate shouldBe at.toLocalDate()
            sleep.stages.first() shouldBe first
            sleep.duration(SleepStage.REM) shouldBe Duration.ofHours(2)
            sleep.asleep shouldBe Duration.ofHours(4)
            sleep.unclassified shouldBe Duration.ofHours(1)
            shouldThrow<IllegalArgumentException> { SleepSession(sleep.id, night, immutableListOf(first, first)) }
            shouldThrow<IllegalArgumentException> {
                SleepSession(sleep.id, night.copy(end = at.plusMinutes(10)), immutableListOf(last))
            }
            batch().classify(sleep, "night").key.type shouldBe SleepSession::class
        }

        test("wellness totals use distinct source records and never invent an unreported meal or duration") {
            val span = source.copy(end = at.plusMinutes(45))
            val workout = WorkoutSession(WorkoutSessionId("w"), span, term, active = Duration.ofMinutes(20))
            val water = NutritionIntake(NutritionIntakeId("i"), source, waterMl = zero)
            val sleep = SleepSession(SleepSessionId("night"), span, immutableListOf())
            val date = source.localDate
            val records = listOf(workout, water, sleep)
            val totals = DailyHealthSummary.from(patient, date, records)
            totals.sleepDuration shouldBe null
            totals.activeDuration shouldBe Duration.ofMinutes(20)
            totals.workoutCount shouldBe 1
            totals.waterMl shouldBe zero
            totals.energyConsumedKcal shouldBe null
            DailyHealthSummary.from(patient, date.plusDays(1), records).waterMl shouldBe null
            shouldThrow<IllegalArgumentException> { DailyHealthSummary.from(patient, date, records + water) }
            shouldThrow<IllegalArgumentException> { DailyHealthSummary.from(PatientId("other"), date, records) }
        }

        test("routes must stay within the workout and nutrition must carry a real quantity") {
            val interval = source.copy(end = at.plusMinutes(15))
            val set = WorkoutSet(term, 3, BigDecimal.TEN)
            val point = RoutePoint(at, zero, one)
            val id = WorkoutSessionId("w")
            val session = WorkoutSession(id, interval, term, immutableListOf(set), immutableListOf(point))
            session.route.first().measuredAt shouldBe at
            shouldThrow<IllegalArgumentException> { set.copy(repetitions = 0) }
            shouldThrow<IllegalArgumentException> { point.copy(latitude = BigDecimal("91")) }
            shouldThrow<IllegalArgumentException> {
                WorkoutSession(id, interval, term, route = immutableListOf(point.copy(measuredAt = at.minusMinutes(1))))
            }
            shouldThrow<IllegalArgumentException> { WorkoutSession(id, interval, term, active = Duration.ofHours(1)) }
            shouldThrow<IllegalArgumentException> { NutritionIntake(NutritionIntakeId("n"), source) }
            shouldThrow<IllegalArgumentException> { FoodPortion(term, Quantity(one)) }
            val food = FoodPortion(term, Quantity(one, MeasurementUnit("g")))
            val nutrient = ObservationComponent(term, ObservationResult.Measured(food.amount))
            val meal =
                NutritionIntake(
                    NutritionIntakeId("n"),
                    source,
                    immutableListOf(food),
                    nutrients = immutableListOf(nutrient),
                )
            shouldThrow<IllegalArgumentException> {
                NutritionIntake(meal.id, source, nutrients = immutableListOf(nutrient.copy(result = null)))
            }
            meal.foods.single() shouldBe food
        }
    })
