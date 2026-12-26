package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.reflect.KVisibility
import kotlin.reflect.full.memberFunctions

class ClinicalIntegrityTest :
    FunSpec({
        val patient = PatientId()
        val other = PatientId()
        val exam =
            ImagingStudy(
                patientId = other,
                status = ImagingStudyStatus.CANCELLED,
                studyUid = DicomUid("1.2.3"),
            )

        test("a bare image reference cannot turn another patient's cancelled study into AI evidence") {
            shouldThrow<IllegalArgumentException> { AnalysisEvidence.fromStudy(exam, 1) }
            shouldThrow<IllegalArgumentException> {
                val evidence = AnalysisEvidence(patient, RecordVersion(exam.reference(), 1))
                val job =
                    AIAnalysisJob(
                        patientId = patient,
                        analysisType = AnalysisKind.IMAGING.code,
                        model = AIModel(Code("local"), "example"),
                        input = AIInputReference(patient, Namespace("urn:example:source"), Code("image")),
                        createdAt = personalTime,
                    )
                job.claim(personalTime)
                val artifact =
                    job.request().result(
                        createdAt = personalTime,
                        content = Identifier("result"),
                        evidence = immutableListOf(evidence),
                    )
                job.complete(artifact, personalTime)
            }
        }

        test("a bare media reference cannot stand in for a verified recording") {
            val image =
                Media(
                    status = EventStatus.ENTERED_IN_ERROR,
                    content = Attachment(Code("image/png"), BinaryId()),
                    patientId = other,
                )
            shouldThrow<IllegalArgumentException> { AnalysisEvidence.fromMedia(image, 1) }
            shouldThrow<IllegalArgumentException> { AnalysisEvidence(patient, RecordVersion(image.reference(), 1)) }
        }

        test("completed standalone media can be selected as versioned evidence") {
            val image =
                Media(
                    status = EventStatus.COMPLETED,
                    content = Attachment(Code("image/png"), BinaryId()),
                    patientId = patient,
                )
            val evidence = AnalysisEvidence.fromMedia(image, 2)
            evidence.patientId shouldBe patient
            evidence.source shouldBe RecordVersion(image.reference(), 2)
        }

        test("a checked image cannot be reassigned to a different source via a public copy operation") {
            AnalysisEvidence::class.memberFunctions.any {
                it.name == "copy" && it.visibility == KVisibility.PUBLIC
            } shouldBe false
        }

        val start = OffsetDateTime.parse("2026-03-16T00:10:00+09:00")
        val earlier = start.withOffsetSameInstant(ZoneOffset.UTC)
        val sample = MeasurementSource(PersonalProvider.APPLE_HEALTH.namespace, patient, start, sampleId = "same")
        val alternate = sample.copy(start = earlier)
        val date = start.toLocalDate()

        test("offset corrections never count one provider sample in two daily summaries") {
            val a = NutritionIntake(source = sample, waterMl = 100.toBigDecimal())
            val b = NutritionIntake(source = alternate, waterMl = 100.toBigDecimal())
            a.sourceKey shouldBe b.sourceKey
            for (day in listOf(date, earlier.toLocalDate())) {
                shouldThrow<IllegalArgumentException> { DailyHealthSummary.from(patient, day, listOf(a, b)) }
            }
            DailyHealthSummary.from(patient, date.plusDays(2), listOf(a, b)).waterMl shouldBe null
        }

        test("overlapping step increments require reconciliation even across different provider calendar days") {
            val first = sample.copy(end = start.plusMinutes(20))
            val second = alternate.copy(provider = PersonalProvider.GARMIN.namespace, end = earlier.plusMinutes(10))
            val a = ActivitySample(source = first, metric = ActivityMetric.STEPS, count = 200)
            val b = ActivitySample(source = second, metric = ActivityMetric.STEPS, count = 100)
            shouldThrow<IllegalArgumentException> { DailyHealthSummary.from(patient, date, listOf(a, b)) }
            shouldThrow<IllegalArgumentException> {
                DailyHealthSummary.from(
                    patient,
                    earlier.toLocalDate(),
                    listOf(b, a),
                )
            }
            val flights = ActivitySample(source = second, metric = ActivityMetric.FLIGHTS_CLIMBED, count = 1)
            DailyHealthSummary.from(patient, date, listOf(a, flights)).steps shouldBe 200L
            val adjacent = second.copy(start = earlier.plusMinutes(20), end = earlier.plusMinutes(30))
            val c = ActivitySample(source = adjacent, metric = ActivityMetric.STEPS, count = 90)
            DailyHealthSummary.from(patient, date, listOf(a, c)).steps shouldBe 200L
        }
    })
