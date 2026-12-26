package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.Instant

internal val personalTime = Instant.parse("2026-03-15T10:00:00Z")

internal fun personalAction(id: String): ActionContext =
    ActionContext(
        Identifier(id),
        ActorType.LOCAL_USER,
        Identifier("owner"),
        RecordSource.MANUAL,
        personalTime,
        personalTime,
    )

internal fun personalProfile(
    name: String = "a",
    linked: Boolean = true,
): PersonalProfile =
    PersonalProfile(PersonalProfileId(name), ProfileDetails("Member $name")).also {
        if (linked) it.linkLocal(Patient(PatientId("chart-$name")), personalAction(name))
    }

class PersonalProfileTest :
    FunSpec({
        val at = personalTime
        val reason = CodeableConcept(text = "Verified")

        test("standalone profiles retain member identity without a household or patient") {
            val profile = personalProfile(linked = false)
            profile.memberId shouldBe MemberId("a")
            profile.patientId shouldBe null
            shouldThrow<IllegalStateException> { profile.subject() }
            profile.revise(ProfileDetails("Nickname", locale = "ko-KR"))
            profile.details.locale shouldBe "ko-KR"
            shouldThrow<IllegalArgumentException> { ProfileDetails(" ") }
            shouldThrow<IllegalArgumentException> { ProfileDetails("Member", locale = "") }
            shouldThrow<IllegalStateException> {
                profile.connect(PersonalConnectionId("c"), PersonalProvider.HIRA, ConnectionGrant(at))
            }
            profile.connections.size shouldBe 0
        }

        test("only a confirmed identity decision for this member can bind a chart") {
            val profile = personalProfile(linked = false)
            val identity = SourceIdentity(Namespace("urn:example:source"), Identifier("source-id"), "external")
            val link = IdentityReconciliation(IdentityReconciliationId("link"), profile.memberId, identity)
            link.propose(PatientId("p"), personalAction("propose"), reason)
            shouldThrow<IllegalArgumentException> { profile.link(link) }
            link.confirm(personalAction("confirm"), reason)
            shouldThrow<IllegalArgumentException> { personalProfile("b", false).link(link) }
            profile.link(link)
            profile.subject() shouldBe PersonalSubject(MemberId("a"), PatientId("p"))
            val event = profile.pendingEvents.single() as PersonalPatientLinked
            event.context.requestId shouldBe Identifier("confirm")
            event.subject shouldBe profile.subject()
            shouldThrow<IllegalStateException> { profile.linkLocal(Patient(PatientId("other")), personalAction("new")) }
        }

        test("inactive patients and automated actors cannot create a local binding") {
            val profile = personalProfile(linked = false)
            val patient = Patient(PatientId("p"), status = PatientStatus.ACTIVE)
            val action = personalAction("link")
            shouldThrow<IllegalArgumentException> {
                profile.linkLocal(
                    patient,
                    action.copy(actorType = ActorType.SYSTEM),
                )
            }
            patient.deactivate(at)
            shouldThrow<IllegalArgumentException> { profile.linkLocal(patient, action) }
            profile.patientId shouldBe null
        }

        test("household display order and removal leave both charts untouched") {
            val a = personalProfile()
            val b = personalProfile("b")
            val family = Family(FamilyId("family"), "Household")
            family.description shouldBe null
            family.add(a, CodeableConcept(text = "Self"))
            family.add(b)
            val previous = family.members
            shouldThrow<IllegalArgumentException> { family.add(a) }
            shouldThrow<IllegalArgumentException> { family.arrange(listOf(a.memberId, a.memberId)) }
            family.arrange(listOf(b.memberId, a.memberId))
            family.members.first().memberId shouldBe b.memberId
            family.remove(a.memberId)
            previous.size shouldBe 2
            family.members.size shouldBe 1
            a.patientId shouldBe PatientId("chart-a")
            b.patientId shouldBe PatientId("chart-b")
            a.setActive(false, at)
            shouldThrow<IllegalArgumentException> { family.add(a) }
            shouldThrow<IllegalStateException> { a.revise(ProfileDetails("Changed")) }
            shouldThrow<IllegalArgumentException> { a.setActive(true, at.minusSeconds(1)) }
            a.setActive(false, at)
            a.pendingEvents.size shouldBe 2
            (a.pendingEvents.last() as ProfileActivityChanged).active shouldBe false
        }
    })
