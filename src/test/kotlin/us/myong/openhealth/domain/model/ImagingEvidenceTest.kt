package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.service.ReportIssuance
import java.math.BigDecimal
import java.time.Duration
import java.time.OffsetDateTime

class ImagingEvidenceTest :
    FunSpec({
        val patient = PatientId("one")
        val other = PatientId("other")
        val at = OffsetDateTime.parse("2026-01-02T10:00:00+09:00")
        val term = CodeableConcept(text = "Imaging")
        val studyId = ImagingStudyId("exam")
        val frame = ImagingFrame(studyId, DicomUid("1.2.3"), DicomUid("1.2.3.4"), 2)
        val coding = Coding(Code("test"))
        val clip = MediaSegment(Duration.ofSeconds(2), Duration.ofSeconds(5))
        val annotation = ImageAnnotation(BigDecimal("0.5"), BigDecimal.ONE, "Synthetic region")
        val mediaId = MediaId("video")
        val selection = ReportMedia(mediaId, "Example", clip, annotation)

        fun study(
            owner: PatientId = patient,
            status: ImagingStudyStatus = ImagingStudyStatus.AVAILABLE,
        ): ImagingStudy {
            val image = ImagingInstance(frame.instance, coding, frames = 2)
            val series = ImagingSeries(frame.series, coding, immutableListOf(image))
            return ImagingStudy(studyId, owner, status, DicomUid("1.2"), series = immutableListOf(series))
        }

        fun media(
            owner: PatientId = patient,
            location: ImagingFrame = frame,
            status: EventStatus = EventStatus.COMPLETED,
            seconds: Long = 5,
        ) = Media(
            mediaId,
            status,
            Attachment(Code("video/mp4"), BinaryId("video-content")),
            owner,
            duration = Duration.ofSeconds(seconds),
            modality = term,
            view = term,
            frames = 5,
            sourceFrame = location,
            original = MediaId("original"),
        )

        fun report() =
            DiagnosticReport(
                DiagnosticReportId("report"),
                patient,
                term,
                ReportStatus.PRELIMINARY,
                imagingStudyIds = immutableListOf(studyId),
                media = immutableListOf(selection),
            )

        test("a media report validates the complete patient, study, series, instance and selected clip") {
            val report = report()

            fun reject(
                exam: ImagingStudy,
                image: Media,
            ) {
                shouldThrow<IllegalArgumentException> {
                    ReportIssuance.issue(report, emptyList(), at, listOf(exam), listOf(image))
                }
                report.status shouldBe ReportStatus.PRELIMINARY
                report.pendingEvents.size shouldBe 0
            }
            reject(study(other), media())
            reject(study(status = ImagingStudyStatus.CANCELLED), media())
            reject(study(), media(other))
            reject(study(), media(status = EventStatus.ENTERED_IN_ERROR))
            reject(study(), media(location = frame.copy(series = DicomUid("9"))))
            reject(study(), media(location = frame.copy(instance = DicomUid("8"))))
            reject(study(), media(location = frame.copy(number = 3)))
            reject(study(), media(seconds = 4))
            shouldThrow<IllegalArgumentException> { ReportIssuance.issue(report, emptyList(), at) }
            ReportIssuance.issue(report, emptyList(), at, listOf(study()), listOf(media()))
            report.status shouldBe ReportStatus.FINAL
            report.pendingEvents.size shouldBe 1
        }

        test("numeric frame indexes, coordinates, segments and MIME types reject invalid input") {
            shouldThrow<IllegalArgumentException> { frame.copy(number = 0) }
            shouldThrow<IllegalArgumentException> { annotation.copy(x = BigDecimal("1.01")) }
            shouldThrow<IllegalArgumentException> { clip.copy(start = clip.end) }
            shouldThrow<IllegalArgumentException> { Attachment(Code("video"), BinaryId("bad")) }
            study().contains(frame.copy(studyId = ImagingStudyId("other"))) shouldBe false
        }

        test("a signed attachment can stand alone while an empty final report cannot") {
            val id = DiagnosticReportId("form")
            val pdf = Attachment(Code("application/pdf"), BinaryId("pdf"))
            val draft =
                DiagnosticReport(id, patient, term, ReportStatus.REGISTERED, presentedForms = immutableListOf(pdf))
            ReportIssuance.issue(draft, emptyList(), at)
            draft.presentedForms.single() shouldBe pdf
            shouldThrow<IllegalArgumentException> { DiagnosticReport(id, patient, term, ReportStatus.FINAL) }
        }

        test("observation lineage combines older observation IDs and heterogeneous R4 sources") {
            val parent = ObservationId("prior")
            val child =
                Observation(
                    ObservationId("child"),
                    patient,
                    term,
                    ObservationStatus.FINAL,
                    ObservationResult.Count(1),
                    derivedFrom = immutableListOf(parent),
                    sources = immutableListOf(study().reference(), media().reference()),
                )
            child.sources.size shouldBe 3
            child.derivedFrom.single() shouldBe parent
            shouldThrow<IllegalArgumentException> {
                Observation(
                    child.id,
                    patient,
                    term,
                    ObservationStatus.FINAL,
                    sources = immutableListOf(Patient(patient).reference()),
                )
            }
            shouldThrow<IllegalArgumentException> {
                Observation(
                    child.id,
                    patient,
                    term,
                    ObservationStatus.FINAL,
                    sources = immutableListOf(child.reference()),
                )
            }
        }

        test("analysis links pin exact frames and segments from the versions used by an attempt") {
            val evidence = AnalysisEvidence.fromFrame(study(), 3, frame)
            val video = AnalysisEvidence.fromSegment(media(), 4, clip, study())
            shouldThrow<IllegalArgumentException> { AnalysisEvidence.fromSegment(media(), 4, clip) }
            shouldThrow<IllegalArgumentException> { AnalysisEvidence.fromSegment(media(), 4, clip, study(other)) }
            shouldThrow<IllegalArgumentException> { AnalysisEvidence.fromFrame(study(), 3, frame.copy(number = 3)) }
            shouldThrow<IllegalArgumentException> { AnalysisEvidence.fromSegment(media(seconds = 3), 4, clip) }
            val job =
                AIAnalysisJob(
                    AIAnalysisJobId("j"),
                    patient,
                    AnalysisKind.IMAGING.code,
                    AIModel(Code("test"), "test"),
                    AIInputReference(patient, Namespace("urn:example:source"), Code("x")),
                    at.toInstant(),
                )
            job.kind shouldBe AnalysisKind.IMAGING
            job.claim(at.toInstant())
            val result =
                job.request().result(
                    AIAnalysisArtifactId("result"),
                    at.toInstant(),
                    Identifier("output"),
                    immutableListOf(evidence, video),
                )
            job.complete(result, at.toInstant())
            val report = AIInsightReport(AIInsightReportId("insight"), result)
            val traceId = AIRecommendationTraceId("trace")
            val trace = report.recommendation(traceId, term, immutableListOf(evidence))
            trace.reportId shouldBe report.id
            trace.evidence.single().frame shouldBe frame
            trace.patientId shouldBe patient
            val stale = AnalysisEvidence.fromFrame(study(), 2, frame)
            shouldThrow<IllegalArgumentException> { report.recommendation(traceId, term, immutableListOf(stale)) }
        }

        test("all legacy kinds round-trip including both organ analysis queues") {
            AnalysisKind.entries.size shouldBe 14
            AnalysisKind.entries.forEach { AnalysisKind.from(it.code) shouldBe it }
            AnalysisKind.from(Code("lungAnalysis")) shouldBe AnalysisKind.LUNG_ANALYSIS
            AnalysisKind.from(Code("liverAnalysis")) shouldBe AnalysisKind.LIVER_ANALYSIS
            AnalysisKind.from(Code("future-kind")) shouldBe null
        }
    })
