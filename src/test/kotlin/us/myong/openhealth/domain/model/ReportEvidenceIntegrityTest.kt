package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.service.ReportIssuance
import java.time.OffsetDateTime
import java.time.ZoneOffset

class ReportEvidenceIntegrityTest :
    FunSpec({
        val at = OffsetDateTime.parse("2026-03-15T10:00:00Z")
        val patient = PatientId()
        val attachment = Attachment(Code("image/png"), BinaryId())
        val future = ClinicalTime.At(at.plusNanos(1))
        val simultaneous = ClinicalTime.At(at.withOffsetSameInstant(ZoneOffset.ofHours(9)))

        fun report(
            image: Media? = null,
            form: Attachment? = null,
            studies: List<ImagingStudy> = emptyList(),
        ) = DiagnosticReport(
            patientId = patient,
            code = CodeableConcept(text = "Synthetic report"),
            status = ReportStatus.PRELIMINARY,
            conclusion = "Synthetic",
            media = ImmutableList(listOfNotNull(image?.let { ReportMedia(it.id) })),
            presentedForms = ImmutableList(listOfNotNull(form)),
            imagingStudyIds = ImmutableList(studies.map { it.id }),
        )

        fun media(
            created: ClinicalTiming?,
            file: Attachment = attachment,
        ) = Media(status = EventStatus.COMPLETED, content = file, patientId = patient, created = created)

        fun reject(
            image: Media? = null,
            form: Attachment? = null,
            studies: List<ImagingStudy> = emptyList(),
        ) {
            val draft = report(image, form, studies)
            shouldThrow<IllegalArgumentException> {
                ReportIssuance.issue(draft, emptyList(), at, studies, listOfNotNull(image))
            }
            draft.status shouldBe ReportStatus.PRELIMINARY
            draft.issuedAt shouldBe null
            draft.pendingEvents.isEmpty() shouldBe true
        }

        test("finalization rejects media collected after issuance") {
            reject(media(future))
        }

        test("a completed recording cannot end after issuance or start in a future year") {
            reject(media(ClinicalPeriod(simultaneous, future)))
            reject(media(ClinicalPeriod(start = ClinicalTime.On(ClinicalDate(2027)))))
        }

        test("an attached image file cannot be created after issuance") {
            reject(media(simultaneous, attachment.copy(created = future)))
        }

        test("an attached report form cannot be created after issuance") {
            reject(form = attachment.copy(created = future))
        }

        test("unknown, partial and equivalent source times do not fabricate a future acquisition") {
            for (time in listOf(null, simultaneous, ClinicalTime.On(ClinicalDate(2026, 3, 16)))) {
                val image = media(time, attachment.copy(created = simultaneous))
                val draft = report(image)
                ReportIssuance.issue(draft, emptyList(), at, media = listOf(image))
                draft.status shouldBe ReportStatus.FINAL
            }
        }

        fun exam(
            study: String,
            series: String,
            instance: String,
        ): ImagingStudy {
            val item = ImagingInstance(DicomUid(instance), Coding(Code("1.2.840.10008.5.1.4.1.1.2")))
            val group = ImagingSeries(DicomUid(series), ImagingModality.CT.coding(), immutableListOf(item))
            return ImagingStudy(
                patientId = patient,
                status = ImagingStudyStatus.AVAILABLE,
                studyUid = DicomUid(study),
                series = immutableListOf(group),
            )
        }

        val first = exam("1.2", "1.2.1", "1.2.1.1")

        test("DICOM identity cannot change roles across two studies") {
            reject(studies = listOf(first, exam("1.3", "1.2", "1.3.1.1")))
        }

        test("a series or instance cannot be attributed to two studies") {
            reject(studies = listOf(first, exam("1.3", "1.2.1", "1.3.1.1")))
            reject(studies = listOf(first, exam("1.3", "1.3.1", "1.2.1.1")))
        }

        test("two studies may share a SOP class and modality") {
            val exams = listOf(first, exam("1.3", "1.3.1", "1.3.1.1"))
            val draft = report(studies = exams)
            ReportIssuance.issue(draft, emptyList(), at, exams)
            draft.status shouldBe ReportStatus.FINAL
        }
    })
