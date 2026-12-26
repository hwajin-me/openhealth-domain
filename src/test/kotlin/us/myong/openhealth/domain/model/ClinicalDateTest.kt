package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class ClinicalDateTest :
    FunSpec({
        test("year precision retains missing components and spans the inclusive year") {
            val date = ClinicalDate(2024)

            date.year shouldBe 2024
            date.month shouldBe null
            date.day shouldBe null
            date.earliest shouldBe LocalDate.of(2024, 1, 1)
            date.latest shouldBe LocalDate.of(2024, 12, 31)
        }

        test("month precision spans the inclusive month without adding a day") {
            val date = ClinicalDate(2023, 4)

            date.month shouldBe 4
            date.day shouldBe null
            date.earliest shouldBe LocalDate.of(2023, 4, 1)
            date.latest shouldBe LocalDate.of(2023, 4, 30)
        }

        test("day precision has identical inclusive bounds") {
            val date = ClinicalDate(2024, 12, 31)

            date.day shouldBe 31
            date.earliest shouldBe LocalDate.of(2024, 12, 31)
            date.latest shouldBe date.earliest
        }

        test("February bounds respect leap years and century rules") {
            ClinicalDate(2024, 2).latest shouldBe LocalDate.of(2024, 2, 29)
            ClinicalDate(2000, 2).latest shouldBe LocalDate.of(2000, 2, 29)
            ClinicalDate(1900, 2).latest shouldBe LocalDate.of(1900, 2, 28)
            ClinicalDate(2023, 2).latest shouldBe LocalDate.of(2023, 2, 28)
            ClinicalDate(2024, 2, 29).earliest shouldBe LocalDate.of(2024, 2, 29)
            ClinicalDate(2000, 2, 29).latest shouldBe LocalDate.of(2000, 2, 29)
        }

        test("years at both supported boundaries are accepted") {
            ClinicalDate(1).earliest shouldBe LocalDate.of(1, 1, 1)
            ClinicalDate(9999).latest shouldBe LocalDate.of(9999, 12, 31)
        }

        test("out of range years are rejected") {
            listOf(Int.MIN_VALUE, -1, 0, 10000, Int.MAX_VALUE).forEach { year ->
                shouldThrow<IllegalArgumentException> { ClinicalDate(year) }
            }
        }

        test("a day without a month is rejected") {
            shouldThrow<IllegalArgumentException> { ClinicalDate(2024, day = 1) }
        }

        test("out of range months and days are rejected") {
            listOf(Int.MIN_VALUE, 0, 13, Int.MAX_VALUE).forEach { month ->
                shouldThrow<IllegalArgumentException> { ClinicalDate(2024, month) }
            }
            listOf(Int.MIN_VALUE, 0, 32, Int.MAX_VALUE).forEach { day ->
                shouldThrow<IllegalArgumentException> { ClinicalDate(2024, 1, day) }
            }
        }

        test("impossible calendar dates are rejected") {
            shouldThrow<IllegalArgumentException> { ClinicalDate(2023, 2, 29) }
            shouldThrow<IllegalArgumentException> { ClinicalDate(1900, 2, 29) }
            shouldThrow<IllegalArgumentException> { ClinicalDate(2024, 2, 30) }
            shouldThrow<IllegalArgumentException> { ClinicalDate(2024, 4, 31) }
        }

        test("copy preserves precision and validates changed components") {
            ClinicalDate(2024, 2).copy(year = 2023) shouldBe ClinicalDate(2023, 2)
            shouldThrow<IllegalArgumentException> { ClinicalDate(2024, 2, 29).copy(year = 2023) }
            shouldThrow<IllegalArgumentException> { ClinicalDate(2024, 2, 29).copy(month = null) }
        }
    })
