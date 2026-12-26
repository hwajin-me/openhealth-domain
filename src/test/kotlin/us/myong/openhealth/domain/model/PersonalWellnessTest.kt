package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.OffsetDateTime

class PersonalWellnessTest :
    FunSpec({
        val instant = OffsetDateTime.parse("2026-03-16T09:45:00+09:00")
        val date = instant.toLocalDate()
        val profile = personalProfile()
        val patient = profile.subject().patientId
        val provider = PersonalProvider.APPLE_HEALTH
        val point = MeasurementSource(provider.namespace, patient, instant, deviceId = DeviceId(), sampleId = "watch")
        val interval = point.copy(end = instant.plusMinutes(15))
        val symptom = SymptomEntry(KcdSymptom.R51.concept(), SymptomSeverity.SEVEN, duration = "10 min")
        val entry = DailyEntry(symptoms = immutableListOf(symptom))

        test("an unlinked member can journal symptoms and preserve a free-text symptom without assigning a disease") {
            val owner = personalProfile(linked = false)
            val other = SymptomEntry(CodeableConcept(text = "User reported symptom"))
            val journal = DailyCheckIn(profile = owner, date = date, entry = entry)
            journal.entry.symptoms
                .single()
                .knownSymptom shouldBe KcdSymptom.R51
            journal.amend(owner, DailyEntry(symptoms = immutableListOf(other)))
            journal.entry.symptoms
                .single()
                .knownSymptom shouldBe null
            shouldThrow<IllegalArgumentException> { entry.copy(symptoms = immutableListOf(symptom, symptom)) }
            shouldThrow<IllegalArgumentException> { symptom.copy(frequency = " ") }
            for (level in 1..10) SymptomSeverity.from(level).score shouldBe level
            shouldThrow<IllegalArgumentException> { SymptomSeverity.from(0) }
            shouldThrow<IllegalArgumentException> { SymptomSeverity.from(11) }
            SymptomLog(personalTime, severity = 3).severityLevel shouldBe SymptomSeverity.THREE
        }

        test("explicit condition association checks owner, chart, day, replay and preserves the original check-in") {
            val journal = DailyCheckIn(profile = profile, date = date, entry = entry)
            val problem = MemberCondition(patientId = patient, memberId = profile.memberId)
            val foreign = personalProfile("foreign")
            val theirs = DailyCheckIn(profile = foreign, date = date, entry = entry)
            shouldThrow<IllegalArgumentException> { problem.recordSymptoms(foreign, journal, instant) }
            shouldThrow<IllegalArgumentException> { problem.recordSymptoms(profile, theirs, instant) }
            shouldThrow<IllegalArgumentException> { problem.recordSymptoms(profile, journal, instant.plusDays(1)) }
            problem.symptomLogs.isEmpty() shouldBe true
            problem.recordSymptoms(profile, journal, instant)
            shouldThrow<IllegalArgumentException> { problem.recordSymptoms(profile, journal, instant) }
            val snapshot = problem.symptomLogs.single()
            shouldThrow<IllegalArgumentException> { problem.recordSymptoms(snapshot) }
            journal.amend(profile, DailyEntry(weightKg = BigDecimal("70.5")))
            journal.weightObservation(profile).code.contains(LoincTerm.L29463_7) shouldBe true
            snapshot.checkInId shouldBe journal.id
            snapshot.entries.single().severity shouldBe SymptomSeverity.SEVEN
            snapshot.symptoms.single().contains(KcdSymptom.R51) shouldBe true
            snapshot.recordedAt shouldBe instant.toInstant()
        }

        test("daily increments keep zero and null separate and are distinct import channels") {
            val first = ActivitySample(source = interval, metric = ActivityMetric.STEPS, count = 12)
            val second =
                ActivitySample(
                    source = point.copy(start = interval.end!!, end = instant.plusMinutes(30), sampleId = "next"),
                    metric = ActivityMetric.STEPS,
                    count = 15,
                )
            val flights = ActivitySample(source = interval, metric = ActivityMetric.FLIGHTS_CLIMBED, count = 0)
            val records = listOf(second, flights, first)
            val day = DailyHealthSummary.from(patient, date, records)
            day.steps shouldBe 27L
            day.flightsClimbed shouldBe 0L
            DailyHealthSummary.from(patient, date.plusDays(1), records).steps shouldBe null
            val link = profile.connect(provider = provider, grant = ConnectionGrant(personalTime))
            val run = link.start(profile, personalTime)
            val batch = run.newBatch()
            batch
                .classify(first, "first")
                .key.channel
                ?.metric shouldBe ActivityMetric.STEPS.code
            batch
                .classify(flights, "flights")
                .key.channel
                ?.metric shouldBe ActivityMetric.FLIGHTS_CLIMBED.code
            batch.counts().created shouldBe 2
        }

        test("overlapping sources and cross-midnight totals need reconciliation before adding them") {
            fun sample(source: MeasurementSource) =
                ActivitySample(source = source, metric = ActivityMetric.STEPS, count = 5)
            val first = sample(interval)
            val overlapping = interval.copy(provider = PersonalProvider.GARMIN.namespace)
            shouldThrow<IllegalArgumentException> {
                DailyHealthSummary.from(patient, date, listOf(first, sample(overlapping)))
            }
            val exercise = CodeableConcept(text = "Walk")
            val a = WorkoutSession(source = interval, exercise = exercise)
            val b = WorkoutSession(source = overlapping, exercise = exercise)
            shouldThrow<IllegalArgumentException> { DailyHealthSummary.from(patient, date, listOf(a, b)) }
            val midnight = instant.plusDays(1).withHour(0).withMinute(0)
            sample(interval.copy(end = midnight)).activityDate shouldBe date
            shouldThrow<IllegalArgumentException> { sample(interval.copy(end = midnight.plusSeconds(1))) }
            shouldThrow<IllegalArgumentException> { sample(point) }
            shouldThrow<IllegalArgumentException> {
                ActivitySample(source = interval, metric = ActivityMetric.STEPS, count = -1)
            }
        }

        test("manual and device vitals retain offset, unit, patient, provenance and category") {
            for (kind in VitalSign.entries) {
                val reading = VitalReading.Scalar(kind, BigDecimal.TEN)
                val observation = reading.observation(profile, point)
                observation.status shouldBe ObservationStatus.PRELIMINARY
                observation.device?.id shouldBe point.deviceId
                observation.measurement shouldBe point
                observation.effective shouldBe ClinicalTime.At(instant)
                observation.code.contains(kind.term) shouldBe true
                observation.categories
                    .single()
                    .codings
                    .single()
                    .code shouldBe Code("vital-signs")
                val result = observation.result as ObservationResult.Measured
                result.quantity.unit shouldBe kind.unit.measurement
            }
            val fahrenheit =
                VitalReading.Scalar(
                    VitalSign.BODY_TEMPERATURE,
                    BigDecimal("98.1"),
                    ClinicalUnit.FAHRENHEIT,
                )
            val manual = fahrenheit.manual(profile, instant)
            manual.measurement?.sampleId shouldBe manual.id.value
            val measured = (manual.result as ObservationResult.Measured).quantity
            measured.value shouldBe BigDecimal("98.1")
            measured.unit?.code shouldBe Code("[degF]")
            shouldThrow<IllegalArgumentException> { fahrenheit.observation(personalProfile("outsider"), point) }
            shouldThrow<IllegalStateException> { fahrenheit.manual(personalProfile(linked = false), instant) }
            shouldThrow<IllegalArgumentException> { VitalReading.Scalar(VitalSign.WEIGHT, BigDecimal.ZERO) }
            shouldThrow<IllegalArgumentException> {
                VitalReading.Scalar(
                    VitalSign.OXYGEN_SATURATION,
                    BigDecimal("101"),
                )
            }
            shouldThrow<IllegalArgumentException> { fahrenheit.copy(unit = ClinicalUnit.KILOGRAM) }
        }

        test("blood pressure stores two LOINC components, an explicit missing reason and an optional mean") {
            val reason = CodeableConcept(text = "Not measured")
            val partial = VitalReading.BloodPressure(BigDecimal("122"), null, reason)
            val result = partial.manual(profile, instant)
            result.result shouldBe null
            result.code.contains(LoincTerm.L85354_9) shouldBe true
            result.components.map { it.code.knownTerms.single() } shouldBe listOf(LoincTerm.L8480_6, LoincTerm.L8462_4)
            result.components[1].result shouldBe ObservationResult.Absent(reason)
            val pressure = (result.components.first().result as ObservationResult.Measured).quantity
            pressure.unit?.code shouldBe Code("mm[Hg]")
            val complete = partial.copy(diastolic = BigDecimal("80"), mean = BigDecimal("94"), absentReason = null)
            complete
                .manual(profile, instant)
                .components
                .last()
                .code
                .contains(LoincTerm.L8478_0) shouldBe true
            shouldThrow<IllegalArgumentException> { partial.copy(absentReason = null) }
            shouldThrow<IllegalArgumentException> { partial.copy(systolic = null) }
            shouldThrow<IllegalArgumentException> { complete.copy(absentReason = reason) }
            shouldThrow<IllegalArgumentException> { complete.copy(mean = BigDecimal("-1")) }
        }
    })
