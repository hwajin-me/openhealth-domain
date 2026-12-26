package us.myong.openhealth.domain.model

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.port.ClinicalTerminology

class MedicalTerminologyTest :
    FunSpec({
        test("every system URI and catalog code has a single exact reverse mapping") {
            val input = requireNotNull(javaClass.getResourceAsStream("/medical-terms.tsv"))
            val rows = input.bufferedReader().use { it.readLines() }
            val expected = rows.toSet()
            val actual = mutableSetOf<String>()
            for (system in MedicalCodeSystem.entries) {
                MedicalCodeSystem.from(system.namespace) shouldBe system
                actual.add("MedicalCodeSystem\t${system.name}\t${system.namespace.value}") shouldBe true
            }
            for (term in medicalCatalogs.flatten()) {
                val raw = term.coding(version = "v1")
                raw.medicalSystem shouldBe term.system
                raw.knownTerm shouldBe term
                raw.version shouldBe "v1"
                term.concept().contains(term) shouldBe true
                term.concept().knownTerms.single() shouldBe term
                actual.add("${term.javaClass.simpleName}\t${term.system.name}\t${term.code.value}") shouldBe true
            }
            actual shouldBe expected
            actual.size shouldBe rows.size
        }

        test("legacy catalogs retain exact case, punctuation, and separate provider identifiers") {
            KcdDiagnosis.A08_0
                .coding()
                .code.value shouldBe "A08.0"
            ExerciseCondition.M75_10
                .coding()
                .code.value shouldBe "M75.10"
            VaccineTerm.FLU
                .coding()
                .code.value shouldBe "Flu"
            ExerciseTerm.CHEST_BENCH_PRESS
                .coding()
                .code.value shouldBe "chest-bench-press"
            CheckupProcedure.CT_CHEST
                .coding()
                .code.value shouldBe "ct-chest"
            AllergenTerm.PEANUT.display shouldBe "땅콩"
            AllergenTerm.PEANUT.system shouldBe MedicalCodeSystem.ALLERGEN
            BodyMetric.entries.forEach {
                it.unit shouldBe it.clinicalUnit.code.value
                ClinicalUnit.from(BodyMeasurement(it, java.math.BigDecimal.ONE).quantity.unit!!) shouldBe
                    it.clinicalUnit
            }
        }

        test("a translated historical code retains its original system, version and display") {
            val local = Coding(Code("I10"), Namespace("urn:example:legacy"), "1", "Local")
            val icd = MedicalCodeSystem.ICD_10.coding(Code("I10"))
            val kr = MedicalCodeSystem.KCD_8.coding(Code("I10"))
            val known = KcdDiagnosis.I10.coding("legacy")
            val term = CodeableConcept(immutableListOf(local, icd, kr, known), "Recorded")
            val patient = PatientId()
            val condition = Condition(patientId = patient, code = term, status = ConditionStatus.ACTIVE)
            condition.diagnoses.single() shouldBe KcdDiagnosis.I10
            condition.code.codings shouldBe listOf(local, icd, kr, known)
            local.medicalSystem shouldBe null
            local.knownTerm shouldBe null
            kr.knownTerm shouldBe null
            icd.knownTerm shouldBe null
            known.copy(code = Code("i10")).knownTerm shouldBe null
            Coding(Code("I10")).knownTerm shouldBe null
            val problem = MemberCondition(patientId = patient, memberId = MemberId(), primaryDiagnosis = known)
            problem.diagnosis shouldBe KcdDiagnosis.I10
            val unavailable = ClinicalTerminology { _, _ -> TermValidation.UNKNOWN_VERSION }
            unavailable.validate(known, null) shouldBe TermValidation.UNKNOWN_VERSION
        }

        test("KR department, qualification, modality and disease codes never resolve by display alone") {
            KoreanQualification.RADIOLOGY
                .coding()
                .code.value shouldBe "영상의학과"
            KoreanConditionCategory.CHIEF_COMPLAINT.code.value shouldBe "주호소"
            HiraDepartment.C_01
                .coding()
                .code.value shouldBe "01"
            KcdSymptom.R51.display shouldBe "두통"
            val ct = ImagingModality.CT.coding()
            ct.copy(display = "Other presentation").knownTerm shouldBe ImagingModality.CT
            ct.copy(system = MedicalCodeSystem.LOINC.namespace).knownTerm shouldBe null
            BodyLaterality.LEFT.coding().code shouldBe Code("419161000")
            for (unit in ClinicalUnit.entries) {
                ClinicalUnit.from(unit.measurement) shouldBe unit
                ClinicalUnit.from(unit.measurement.copy(system = Namespace("urn:example:unit"))) shouldBe null
            }
        }
    })
