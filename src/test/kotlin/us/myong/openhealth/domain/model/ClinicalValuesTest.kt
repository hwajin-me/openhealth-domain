package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.OffsetDateTime

class ClinicalValuesTest :
    FunSpec({

        test("identity, namespaces, and codes preserve case and reject empty input") {
            PatientId("p-01").value shouldBe "p-01"
            shouldThrow<IllegalArgumentException> { EncounterId(" ") }
            shouldThrow<IllegalArgumentException> { Identifier("") }
            shouldThrow<IllegalArgumentException> { Namespace("relative") }
            listOf("", " code", "code ", "two  spaces", "a\tb", "a\nb").forEach {
                shouldThrow<IllegalArgumentException> { Code(it) }
            }
            (Code("a") == Code("A")) shouldBe false
        }

        test("text-only terms and multiple translations are distinct from a missing concept") {
            val system = Namespace("urn:example:lab")
            val other = Namespace("urn:example:translation")
            val coding = Coding(Code("A"), system, version = "1", display = "Test", userSelected = true)
            val terms = mutableListOf(coding, Coding(Code("B"), other))
            val concept = CodeableConcept(ImmutableList(terms), "Original")
            terms.clear()
            concept.codings.size shouldBe 2
            concept.contains(system, Code("A")) shouldBe true
            concept.contains(other, Code("A")) shouldBe false
            concept.codings.first().userSelected shouldBe true
            concept.copy() shouldBe concept
            CodeableConcept(text = "Uncoded").codings.isEmpty() shouldBe true
            shouldThrow<IllegalArgumentException> { CodeableConcept() }
            shouldThrow<IllegalArgumentException> { concept.copy(text = " ") }
        }

        test("quantities retain decimal precision, units and comparators without implicit conversion") {
            val unit = MeasurementUnit("milligrams", Code("mg"), Namespace("http://unitsofmeasure.org"))
            val low = Quantity(BigDecimal("-1.00"), unit)
            val high = Quantity(BigDecimal.ZERO, unit.copy(display = "mg"))
            QuantityRange(low, high).low?.value?.scale() shouldBe 2
            QuantityRange(high = high).low shouldBe null
            shouldThrow<IllegalArgumentException> { QuantityRange() }
            shouldThrow<IllegalArgumentException> { QuantityRange(high, low) }
            shouldThrow<IllegalArgumentException> { QuantityRange(low, high.copy(unit = null)) }
            shouldThrow<IllegalArgumentException> { QuantityRange(low, high.copy(unit = unit.copy(code = Code("g")))) }
            shouldThrow<IllegalArgumentException> { QuantityRange(low.copy(comparator = QuantityComparator.LESS_THAN)) }
            shouldThrow<IllegalArgumentException> { Ratio(low, high) }
            shouldThrow<IllegalArgumentException> { MeasurementUnit(system = unit.system) }
            shouldThrow<IllegalArgumentException> { MeasurementUnit(code = Code("mg")) }
            shouldThrow<IllegalArgumentException> { unit.copy(system = null) }
            MeasurementUnit(display = "local unit").code shouldBe null
        }

        test("calendar dates and instants may overlap across an offset boundary") {
            val date = ClinicalTime.On(ClinicalDate(2025, 5, 10))
            val previousDay = ClinicalTime.At(OffsetDateTime.parse("2025-05-09T20:00:00-05:00"))
            val nextDay = ClinicalTime.At(OffsetDateTime.parse("2025-05-11T06:00:00+09:00"))
            ClinicalPeriod(date, previousDay).end shouldBe previousDay
            ClinicalPeriod(nextDay, date).start shouldBe nextDay
            shouldThrow<IllegalArgumentException> {
                ClinicalPeriod(date, ClinicalTime.At(previousDay.timestamp.minusDays(1)))
            }
            shouldThrow<IllegalArgumentException> {
                ClinicalPeriod(ClinicalTime.At(nextDay.timestamp.plusDays(1)), date)
            }
        }

        test("a period respects offsets, permits open bounds, and only rejects definite inversions") {
            val earlier = ClinicalTime.At(OffsetDateTime.parse("2026-03-02T08:00:00+09:00"))
            val later = ClinicalTime.At(OffsetDateTime.parse("2026-03-01T23:05:00Z"))
            ClinicalPeriod(earlier, later).start shouldBe earlier
            ClinicalPeriod(end = earlier).start shouldBe null
            shouldThrow<IllegalArgumentException> { ClinicalPeriod(later, earlier) }
            shouldThrow<IllegalArgumentException> { ClinicalPeriod() }
            val year = ClinicalTime.On(ClinicalDate(2026))
            ClinicalPeriod(earlier, year).end shouldBe year
            shouldThrow<IllegalArgumentException> { ClinicalPeriod(ClinicalTime.On(ClinicalDate(2027)), year) }
        }
    })
