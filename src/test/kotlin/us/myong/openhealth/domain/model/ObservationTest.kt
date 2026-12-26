package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.OffsetDateTime

class ObservationTest :
    FunSpec({

        val patient = PatientId("one")
        val id = ObservationId("obs")
        val testCode = Coding(Code("A"), Namespace("urn:example:lab"))
        val code = CodeableConcept(immutableListOf(testCode))
        val value = ObservationResult.Flag(false)

        test("a panel may have components without a top-level result") {
            val component = ObservationComponent(code, value)
            val panel =
                Observation(id, patient, code, ObservationStatus.PRELIMINARY, components = immutableListOf(component))
            panel.confirm()
            panel.result shouldBe null
            panel.status shouldBe ObservationStatus.FINAL
            panel.components.single().result shouldBe value
            shouldThrow<IllegalStateException> { panel.confirm() }
        }

        test("a translated component code cannot duplicate the parent value even if the display differs") {
            val alias = testCode.copy(display = "Alias", version = "2")
            val translated = CodeableConcept(immutableListOf(Coding(Code("B")), alias))
            shouldThrow<IllegalArgumentException> {
                Observation(
                    id,
                    patient,
                    code,
                    ObservationStatus.FINAL,
                    value,
                    components = immutableListOf(ObservationComponent(translated, value)),
                )
            }
            shouldThrow<IllegalArgumentException> {
                Observation(id, patient, code, ObservationStatus.FINAL, members = immutableListOf(id))
            }
        }

        test("a panel with only an empty component cannot be confirmed") {
            val panel =
                Observation(
                    id,
                    patient,
                    code,
                    ObservationStatus.PRELIMINARY,
                    components = immutableListOf(ObservationComponent(code)),
                )
            shouldThrow<IllegalStateException> { panel.confirm() }
            panel.status shouldBe ObservationStatus.PRELIMINARY
        }

        test("explicit absence, unknown, zero and false stay distinct") {
            val absent = ObservationResult.Absent(CodeableConcept(text = "Not available"))
            val missing = Observation(id, patient, code, ObservationStatus.PRELIMINARY, absent)
            missing.confirm()
            missing.result shouldBe absent
            val empty = Observation(id, patient, code, ObservationStatus.REGISTERED)
            shouldThrow<IllegalStateException> { empty.confirm() }
            empty.status shouldBe ObservationStatus.REGISTERED
            empty.result shouldBe null
            ObservationResult.Count(0).value shouldBe 0
            value.value shouldBe false
            shouldThrow<IllegalArgumentException> { ReferenceRange() }
            ReferenceRange(text = "Qualitative").bounds shouldBe null
        }

        test("a specimen cannot be received before its collection or be its own parent") {
            val specimen = SpecimenId("s")
            val time = OffsetDateTime.parse("2026-02-01T00:00:00Z")
            val collection = SpecimenCollection(ClinicalTime.At(time))
            shouldThrow<IllegalArgumentException> {
                Specimen(specimen, patient, code, collection = collection, receivedAt = time.minusSeconds(1))
            }
            shouldThrow<IllegalArgumentException> {
                Specimen(
                    specimen,
                    patient,
                    code,
                    parents = immutableListOf(specimen),
                )
            }
        }
    })
