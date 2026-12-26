package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.service.ReportIssuance
import java.math.BigDecimal
import java.time.OffsetDateTime

class RadiologyTest :
    FunSpec({
        val patient = PatientId()
        val at = OffsetDateTime.parse("2026-03-15T10:00:00Z")
        val action = personalAction("radiology")
        val ct = ImagingModality.CT.coding()
        val instance = ImagingInstance(DicomUid("1.2.3.4"), Coding(Code("1.2.840.10008.5.1.4.1.1.2")), 1, 3)
        val series =
            ImagingSeries(
                DicomUid("1.2.3"),
                ct,
                immutableListOf(instance),
                laterality = BodyLaterality.LEFT.coding(),
                started = at,
            )
        val term = CodeableConcept(text = "Synthetic finding")
        val frame = ImagingFrame(ImagingStudyId(), series.uid, instance.uid, 3)

        fun study(
            id: ImagingStudyId = frame.studyId,
            status: ImagingStudyStatus = ImagingStudyStatus.AVAILABLE,
            groups: ImmutableList<ImagingSeries> = immutableListOf(series),
        ) = ImagingStudy(
            id,
            patient,
            status,
            DicomUid("1.2"),
            modalities = immutableListOf(ct),
            series = groups,
        )

        fun finding(
            location: ImagingFrame = frame,
            side: BodyLaterality = BodyLaterality.LEFT,
            size: Quantity? = null,
        ) = RadiologyFinding(
            term,
            immutableListOf(location),
            side = side,
            size = size,
            window = DicomWindow(BigDecimal.ZERO, BigDecimal.TEN),
        )

        fun report(
            item: RadiologyFinding,
            studies: ImmutableList<ImagingStudyId> = immutableListOf(frame.studyId),
        ) = DiagnosticReport(
            patientId = patient,
            code = term,
            status = ReportStatus.PRELIMINARY,
            imagingStudyIds = studies,
            imagingFindings = immutableListOf(item),
        )

        test("registration, acquisition, publication and error correction keep DICOM identities separate") {
            val exam = study(status = ImagingStudyStatus.REGISTERED, groups = immutableListOf())
            shouldThrow<IllegalStateException> { exam.makeAvailable(action) }
            exam.addSeries(series)
            exam.listedInstances shouldBe 1
            exam.series.single().acquisition shouldBe ImagingModality.CT
            exam.series.single().side shouldBe BodyLaterality.LEFT
            shouldThrow<IllegalArgumentException> { exam.addSeries(series.copy(uid = DicomUid("1.2.4"))) }
            exam.series.size shouldBe 1
            exam.makeAvailable(action)
            exam.contains(frame) shouldBe true
            exam.status shouldBe ImagingStudyStatus.AVAILABLE
            shouldThrow<IllegalStateException> { exam.addSeries(series) }
            shouldThrow<IllegalStateException> { exam.cancel(action) }
            exam.markEnteredInError(action)
            exam.status shouldBe ImagingStudyStatus.ENTERED_IN_ERROR
            exam.pendingEvents.size shouldBe 2
            shouldThrow<IllegalStateException> { exam.markEnteredInError(action) }
            shouldThrow<IllegalArgumentException> { AnalysisEvidence.fromStudy(exam, 1) }
        }

        test("frame indexes preserve series ownership and change only after valid acquisition") {
            val exam = study(status = ImagingStudyStatus.REGISTERED)
            val next = series.copy(uid = DicomUid("1.2.5"))
            shouldThrow<IllegalArgumentException> { exam.addSeries(next) }
            exam.contains(frame.copy(series = next.uid)) shouldBe false
            val image = instance.copy(uid = DicomUid("1.2.5.1"), frames = null)
            exam.addSeries(next.copy(instances = immutableListOf(image)))
            exam.contains(frame) shouldBe true
            exam.contains(frame.copy(instance = image.uid, number = 1)) shouldBe false
            val newFrame = ImagingFrame(exam.id, next.uid, image.uid)
            exam.contains(newFrame) shouldBe true
            exam.contains(newFrame.copy(number = 2)) shouldBe false
            exam.contains(newFrame.copy(studyId = ImagingStudyId())) shouldBe false
            exam.series.map { it.uid } shouldBe listOf(series.uid, next.uid)
        }

        test("cancellation requires a human and a registered study") {
            val exam = study(status = ImagingStudyStatus.REGISTERED)
            shouldThrow<IllegalArgumentException> { exam.cancel(action.copy(actorType = ActorType.AI_JOB)) }
            exam.cancel(action)
            val event = exam.pendingEvents.single() as ImagingStudyStatusChanged
            event.previous shouldBe ImagingStudyStatus.REGISTERED
            event.status shouldBe ImagingStudyStatus.CANCELLED
            shouldThrow<IllegalStateException> { exam.makeAvailable(action) }
        }

        test("UID collisions across levels, invalid numbers and contradictory modality declarations fail") {
            shouldThrow<IllegalArgumentException> {
                study(
                    groups = immutableListOf(series.copy(uid = DicomUid("1.2"))),
                )
            }
            shouldThrow<IllegalArgumentException> { series.copy(uid = instance.uid) }
            shouldThrow<IllegalArgumentException> { instance.copy(number = -1) }
            shouldThrow<IllegalArgumentException> { series.copy(number = -1) }
            shouldThrow<IllegalArgumentException> {
                study(groups = immutableListOf(series.copy(modality = ImagingModality.MR.coding())))
            }
            shouldThrow<IllegalArgumentException> {
                study(
                    groups = immutableListOf(series.copy(modality = ct.copy(system = Namespace("urn:example:other")))),
                )
            }
            study(groups = immutableListOf(series.copy(modality = ct.copy(display = "Translated"))))
                .series
                .single()
                .acquisition shouldBe ImagingModality.CT
        }

        test("findings validate frames, side, acquisition time and study UID before release") {
            val exam = study()
            val result = report(finding(size = Quantity(BigDecimal.TEN, ClinicalUnit.MILLIMETRE.measurement)))
            shouldThrow<IllegalArgumentException> {
                ReportIssuance.issue(result, emptyList(), at.minusSeconds(1), listOf(exam))
            }
            result.status shouldBe ReportStatus.PRELIMINARY
            result.pendingEvents.size shouldBe 0
            for (invalid in listOf(finding(frame.copy(number = 4)), finding(side = BodyLaterality.RIGHT))) {
                val draft = report(invalid)
                shouldThrow<IllegalArgumentException> { ReportIssuance.issue(draft, emptyList(), at, listOf(exam)) }
                draft.status shouldBe ReportStatus.PRELIMINARY
            }
            val duplicate = study(ImagingStudyId())
            val repeated = report(finding(), immutableListOf(exam.id, duplicate.id))
            shouldThrow<IllegalArgumentException> {
                ReportIssuance.issue(repeated, emptyList(), at, listOf(exam, duplicate))
            }
            ReportIssuance.issue(result, emptyList(), at, listOf(exam))
            result.status shouldBe ReportStatus.FINAL
        }

        test("image annotations and measurement units are checked without guessing a scale") {
            shouldThrow<IllegalArgumentException> { report(finding(frame.copy(studyId = ImagingStudyId()))) }
            shouldThrow<IllegalArgumentException> { finding(size = Quantity(BigDecimal.ONE)) }
            shouldThrow<IllegalArgumentException> {
                finding(
                    size = Quantity(BigDecimal.ONE, ClinicalUnit.LITRE.measurement),
                )
            }
            shouldThrow<IllegalArgumentException> { DicomWindow(BigDecimal.ZERO, BigDecimal.ZERO) }
            shouldThrow<IllegalArgumentException> { RadiologyFinding(term, immutableListOf(frame, frame)) }
            shouldThrow<IllegalArgumentException> {
                finding().copy(
                    frames = immutableListOf(frame, frame.copy(number = 2)),
                    annotation = ImageAnnotation(BigDecimal.ONE, BigDecimal.ONE, "Point"),
                )
            }
        }

        fun job(kind: AnalysisKind) =
            AIAnalysisJob(
                patientId = patient,
                analysisType = kind.code,
                model = AIModel(Code("local"), "example"),
                input = AIInputReference(patient, Namespace("urn:example:source"), Code("image")),
                createdAt = personalTime,
            ).also { it.claim(personalTime) }

        test("imaging AI requires image evidence and one version per record across all cited frames") {
            val job = job(AnalysisKind.IMAGING)
            val request = job.request()
            val evidence = AnalysisEvidence.fromFrame(study(), 1, frame)
            val chart = AnalysisEvidence(patient, RecordVersion(Patient(patient).reference(), 1))
            val content = Identifier("output")
            val invalid =
                request.result(
                    createdAt = personalTime,
                    content = content,
                    evidence = immutableListOf(chart),
                )
            shouldThrow<IllegalArgumentException> { job.complete(invalid, personalTime) }
            shouldThrow<IllegalArgumentException> {
                request.result(
                    createdAt = personalTime,
                    content = content,
                    evidence = immutableListOf(evidence, AnalysisEvidence.fromStudy(study(), 2)),
                )
            }
            val second = AnalysisEvidence.fromFrame(study(), 1, frame.copy(number = 1))
            val result =
                request.result(
                    createdAt = personalTime,
                    content = content,
                    evidence = immutableListOf(evidence, second),
                )
            job.complete(result, personalTime)
            job.execution.resultId shouldBe result.id
        }

        test("mesh and segmented volume metadata are pinned to study evidence and the right analysis kind") {
            val job = job(AnalysisKind.MESH_GENERATION)
            val evidence = immutableListOf(AnalysisEvidence.fromStudy(study(), 2))
            val mesh = ImagingOutput.Mesh(frame.studyId, MeshFormat.STL, 3, 1, 100)

            fun result(output: ImagingOutput) =
                job.request().result(
                    createdAt = personalTime,
                    content = Identifier("blob"),
                    evidence = evidence,
                    imagingOutput = output,
                )
            val region = SegmentedRegion(Coding(Code("organ"), Namespace("urn:example:site")), BigDecimal.ONE)
            shouldThrow<IllegalArgumentException> { region.copy(volumeMl = BigDecimal("-1")) }
            shouldThrow<IllegalArgumentException> { mesh.copy(vertices = 2) }
            shouldThrow<IllegalArgumentException> { result(mesh.copy(studyId = ImagingStudyId())) }
            shouldThrow<IllegalArgumentException> {
                ImagingOutput.Segmentation(frame.studyId, immutableListOf(region, region))
            }
            val segmentation = ImagingOutput.Segmentation(frame.studyId, immutableListOf(region))
            shouldThrow<IllegalArgumentException> { job.complete(result(segmentation), personalTime) }
            job.complete(result(mesh), personalTime)
            job.execution.status shouldBe AIJobStatus.COMPLETED
            val segmentJob = job(AnalysisKind.SEGMENTATION)
            val segmented =
                segmentJob.request().result(
                    createdAt = personalTime,
                    content = Identifier("labels"),
                    evidence = evidence,
                    imagingOutput = segmentation,
                )
            segmentJob.complete(segmented, personalTime)
            segmentJob.execution.status shouldBe AIJobStatus.COMPLETED
        }
    })
