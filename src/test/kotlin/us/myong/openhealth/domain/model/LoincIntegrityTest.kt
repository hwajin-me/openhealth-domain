package us.myong.openhealth.domain.model

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class LoincIntegrityTest :
    FunSpec({
        test("every numeric LOINC term has a valid Mod 10 check digit") {
            LoincTerm.entries.size shouldBe 303
            LoincTerm.entries.count { !hasValidCheckDigit(it.code.value) } shouldBe 0
        }

        test("legacy lab references retain their spelling and label in a separate namespace") {
            LegacyLabTerm.entries.size shouldBe 31
            for (term in LegacyLabTerm.entries) {
                hasValidCheckDigit(term.code.value) shouldBe false
                term.coding().system shouldBe Namespace("urn:openhealth:legacy-lab")
                term.coding().copy(system = MedicalCodeSystem.LOINC.namespace).knownTerm shouldBe null
            }
            val legacy = LegacyLabTerm.L13965_0.coding()
            legacy.code shouldBe Code("13965-0")
            legacy.display shouldBe "호모시스테인"
        }

        test("an incoming invalid LOINC stays unresolved with its original metadata") {
            val original = Coding(Code("13965-0"), MedicalCodeSystem.LOINC.namespace, "legacy", "Original", true)
            val concept = CodeableConcept(immutableListOf(original))
            concept.knownTerms.isEmpty() shouldBe true
            concept.codings.single() shouldBe original
        }
    })

private fun hasValidCheckDigit(code: String): Boolean {
    if (!Regex("[0-9]+-[0-9]").matches(code)) return false
    val digits = code.replace("-", "").reversed()
    val sum =
        digits
            .mapIndexed { index, c ->
                val raw = c.digitToInt() * if (index % 2 == 1) 2 else 1
                if (raw > 9) raw - 9 else raw
            }.sum()
    return sum % 10 == 0
}
