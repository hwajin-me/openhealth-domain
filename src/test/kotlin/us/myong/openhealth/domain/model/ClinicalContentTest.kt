package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.Instant

class ClinicalContentTest :
    FunSpec({

        val system = Namespace("urn:example:diagnoses")
        val canonical = Canonical(system, "2026")
        val publication = Publication(canonical, "Test", PublicationStatus.ACTIVE)

        test("terminology preserves versions and honors explicit exclusion") {
            val code = Code("Dx")
            val item = DefinedConcept(code)
            val catalog =
                CodeSystem(CodeSystemId("codes"), publication, CodeContent.COMPLETE, false, immutableListOf(item))
            catalog.find(Code("dx")) shouldBe item
            shouldThrow<IllegalArgumentException> {
                CodeSystem(
                    catalog.id,
                    publication,
                    CodeContent.COMPLETE,
                    false,
                    immutableListOf(item, item.copy(code = Code("dx"))),
                )
            }
            val allowed = CodeSelection(system, "2026")
            val excluded = CodeSelection(system, "2026", immutableListOf(Code("Other")))
            val set = ValueSet(ValueSetId("v"), publication, immutableListOf(allowed), immutableListOf(excluded))
            set.contains(Coding(code, system, "2026")) shouldBe true
            set.contains(Coding(Code("Other"), system, "2026")) shouldBe false
            set.contains(Coding(code, system, "2025")) shouldBe false
        }

        test(
            "questionnaire submission validates version, type, repeats, required fields and allowed options atomically",
        ) {
            val item = QuestionItem(Code("asked"), QuestionType.BOOLEAN, "Asked?", required = true)
            val selected = Coding(Code("option"), system)
            val choice = QuestionItem(Code("ch"), QuestionType.CHOICE, "Pick", options = immutableListOf(selected))
            val form = Questionnaire(QuestionnaireId("q"), publication, immutableListOf(item, choice))
            val response =
                QuestionnaireResponse(
                    QuestionnaireResponseId("r"),
                    canonical,
                    ResponseStatus.IN_PROGRESS,
                    PatientId("p"),
                )
            val answer = QuestionAnswer(item.linkId, AnswerValue.Flag(false))
            listOf(
                immutableListOf(),
                immutableListOf(answer, answer),
                immutableListOf(answer.copy(value = AnswerValue.Text("false"))),
                immutableListOf(answer, answer.copy(linkId = Code("unknown"))),
                immutableListOf(answer, QuestionAnswer(choice.linkId, AnswerValue.Choice(Coding(Code("other"))))),
            ).forEach {
                shouldThrow<IllegalArgumentException> { response.submit(form, it) }
                response.status shouldBe ResponseStatus.IN_PROGRESS
                response.answers.isEmpty() shouldBe true
            }
            val changed = Questionnaire(form.id, publication.copy(canonical = Canonical(system, "v2")), form.items)
            shouldThrow<IllegalArgumentException> { response.submit(changed, immutableListOf(answer)) }
            response.submit(form, immutableListOf(answer, QuestionAnswer(choice.linkId, AnswerValue.Choice(selected))))
            response.answers.first().value shouldBe AnswerValue.Flag(false)
            shouldThrow<IllegalStateException> { response.submit(form, immutableListOf(answer)) }
        }

        test("DICOM instance identifiers are unique across series within the study") {
            val modality = Coding(Code("TEST"))
            val instance = ImagingInstance(DicomUid("1.2.3.4"), modality)
            val series = ImagingSeries(DicomUid("1.2.3"), modality, immutableListOf(instance))
            shouldThrow<IllegalArgumentException> { DicomUid("1..2") }
            shouldThrow<IllegalArgumentException> { DicomUid("1.02") }
            shouldThrow<IllegalArgumentException> {
                ImagingStudy(
                    ImagingStudyId("s"),
                    PatientId("p"),
                    ImagingStudyStatus.AVAILABLE,
                    DicomUid("1.2"),
                    series = immutableListOf(series, series.copy(uid = DicomUid("1.2.5"))),
                )
            }
        }

        test("document bundles require an identified composition first and a timestamp") {
            val entry = BundleEntry(RecordLink(Composition::class, CompositionId("c")), Namespace("urn:example:c"))
            val identifier = Identifier("one", system)
            val id = BundleId("doc")
            shouldThrow<IllegalArgumentException> { Bundle(id, BundleType.DOCUMENT, immutableListOf(entry)) }
            shouldThrow<IllegalArgumentException> {
                Bundle(id, BundleType.DOCUMENT, immutableListOf(entry, entry), identifier, Instant.EPOCH)
            }
            val doc = Bundle(id, BundleType.DOCUMENT, immutableListOf(entry), identifier, Instant.EPOCH)
            doc.entries.single() shouldBe entry
            shouldThrow<IllegalArgumentException> { Bundle(id, BundleType.COLLECTION, total = 1) }
        }
    })
