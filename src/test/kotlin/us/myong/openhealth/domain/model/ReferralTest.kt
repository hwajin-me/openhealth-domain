package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class ReferralTest :
    FunSpec({
        val date = LocalDate.of(2026, 1, 10)
        val later = date.plusDays(2)
        val origin = ReferralInstitution(OrganizationId("origin"), "Origin clinic")
        val destination = ReferralInstitution(name = "Destination hospital")

        fun referral(): Referral =
            Referral(
                id = Id("referral"),
                conditionId = MemberConditionId("condition"),
                patientId = PatientId("patient"),
                type = ReferralType.SECOND_OPINION,
                urgency = ReferralUrgency.URGENT,
                referralDate = date,
                fromInstitution = origin,
                toInstitution = destination,
                reason = "Specialist assessment",
                fromDoctorName = "Referring clinician",
                toDoctorName = "Receiving clinician",
                department = "Cardiology",
                serviceRequestId = ServiceRequestId("request"),
            )

        fun assertPending(value: Referral) {
            value.status shouldBe ReferralStatus.PENDING
            value.responseDate shouldBe null
            value.responseNotes shouldBe null
        }

        test("legacy codes are explicit and unchanged") {
            ReferralType.entries.map { it.code } shouldBe
                listOf("referral", "return", "second_opinion", "emergency")
            ReferralUrgency.entries.map { it.code } shouldBe listOf("routine", "urgent", "emergent")
            ReferralStatus.entries.map { it.code } shouldBe listOf("pending", "accepted", "completed", "declined")
        }

        test("clinical context and named or identified institutions are retained") {
            val value = referral()
            value.id shouldBe Id<Referral>("referral")
            value.patientId shouldBe PatientId("patient")
            value.conditionId shouldBe MemberConditionId("condition")
            value.type shouldBe ReferralType.SECOND_OPINION
            value.urgency shouldBe ReferralUrgency.URGENT
            value.referralDate shouldBe date
            value.fromInstitution shouldBe origin
            value.toInstitution shouldBe destination
            value.fromDoctorName shouldBe "Referring clinician"
            value.toDoctorName shouldBe "Receiving clinician"
            value.department shouldBe "Cardiology"
            value.reason shouldBe "Specialist assessment"
            value.serviceRequestId shouldBe ServiceRequestId("request")
            ReferralInstitution(id = OrganizationId("known")).name shouldBe null
            assertPending(value)
        }

        test("a referral can omit optional details and service request") {
            val value =
                Referral(
                    Id("minimal"),
                    MemberConditionId("condition"),
                    PatientId("patient"),
                    ReferralType.RETURN,
                    ReferralUrgency.ROUTINE,
                    date,
                    origin,
                    destination,
                    "Return to primary care",
                )
            value.serviceRequestId shouldBe null
            value.fromDoctorName shouldBe null
            value.toDoctorName shouldBe null
            value.department shouldBe null
            value.accept(date)
            value.complete(date)
            value.status shouldBe ReferralStatus.COMPLETED
            value.responseDate shouldBe date
            value.responseNotes shouldBe null
        }

        test("acceptance and completion are ordered and failed responses are atomic") {
            val value = referral()
            shouldThrow<IllegalStateException> { value.complete(date, "Premature") }
            shouldThrow<IllegalArgumentException> { value.accept(date.minusDays(1), "Invalid") }
            assertPending(value)
            value.accept(later, "Appointment arranged")
            shouldThrow<IllegalArgumentException> { value.complete(date, "Invalid completion") }
            shouldThrow<IllegalStateException> { value.accept(later, "Repeated") }
            shouldThrow<IllegalStateException> { value.decline(later, "Too late") }
            value.status shouldBe ReferralStatus.ACCEPTED
            value.responseDate shouldBe later
            value.responseNotes shouldBe "Appointment arranged"
            value.complete(later.plusDays(1), "Assessment complete")
            shouldThrow<IllegalStateException> { value.accept(later.plusDays(2)) }
            shouldThrow<IllegalStateException> { value.decline(later.plusDays(2)) }
            shouldThrow<IllegalStateException> { value.complete(later.plusDays(2)) }
            value.status shouldBe ReferralStatus.COMPLETED
            value.responseDate shouldBe later.plusDays(1)
            value.responseNotes shouldBe "Assessment complete"
        }

        test("decline validates its date and is terminal") {
            val value = referral()
            shouldThrow<IllegalArgumentException> { value.decline(date.minusDays(1), "Invalid") }
            assertPending(value)
            value.decline(date, "Redirect to another department")
            shouldThrow<IllegalStateException> { value.accept(later) }
            shouldThrow<IllegalStateException> { value.decline(later) }
            shouldThrow<IllegalStateException> { value.complete(later) }
            value.status shouldBe ReferralStatus.DECLINED
            value.responseDate shouldBe date
            value.responseNotes shouldBe "Redirect to another department"
        }

        test("completion retains acceptance notes unless explicitly replaced") {
            val value = referral()
            value.accept(date, "Consult requested")
            value.complete(later)
            value.responseNotes shouldBe "Consult requested"
            val cleared = referral()
            cleared.accept(date, "Consult requested")
            cleared.complete(later, null)
            cleared.responseNotes shouldBe null
        }

        test("institution references and referral descriptions cannot be empty") {
            shouldThrow<IllegalArgumentException> { ReferralInstitution() }
            shouldThrow<IllegalArgumentException> { ReferralInstitution(name = " ") }
            shouldThrow<IllegalArgumentException> { ReferralInstitution(OrganizationId("known"), "") }
            shouldThrow<IllegalArgumentException> {
                Referral(
                    Id("invalid"),
                    MemberConditionId("condition"),
                    PatientId("patient"),
                    ReferralType.EMERGENCY,
                    ReferralUrgency.EMERGENT,
                    date,
                    origin,
                    destination,
                    " ",
                )
            }
        }
    })
