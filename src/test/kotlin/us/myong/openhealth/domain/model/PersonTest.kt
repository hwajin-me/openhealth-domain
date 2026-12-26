package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.ZoneOffset

class PersonTest :
    FunSpec({
        val at = personalTime.atOffset(ZoneOffset.UTC)
        val day = at.toLocalDate()
        val term = CodeableConcept(text = "Verified")
        val id = PersonId("person")
        val issuer = Namespace("urn:example:registry")
        val reason = Code("verified")
        val patient = Patient(PatientId("chart"))
        val link = PersonLink(patient.reference(), IdentityAssurance.LEVEL_2)

        fun edit(
            version: Long,
            request: String = "r$version",
        ) = PersonEdit(version, personalAction(request), reason)

        test("a person's shared details keep snapshots and record only the names of changed fields") {
            val person = Person(id)
            val before = person.details
            val updated =
                PersonDetails(
                    immutableListOf(PersonName(text = "Synthetic")),
                    ClinicalDate(1980, 7),
                    AdministrativeGender.UNKNOWN,
                    immutableListOf(ContactPoint(ContactSystem.PHONE, "000")),
                    immutableListOf(Address(city = "Example")),
                )
            person.revise(updated, edit(1))
            person.revise(updated, edit(2))
            before.names.size shouldBe 0
            person.names shouldBe updated.names
            person.birthDate shouldBe updated.birthDate
            person.gender shouldBe AdministrativeGender.UNKNOWN
            person.contacts shouldBe updated.contacts
            person.addresses shouldBe updated.addresses
            person.version shouldBe 2L
            val revised = person.pendingEvents.single() as PersonRevised
            revised.fields.toSet() shouldBe PersonField.entries.toSet()
            revised.edit.reason shouldBe reason
            revised.change shouldBe PersonChange.DETAILS_UPDATED
            person.history.single() shouldBe revised
            val copy = Person.restore(person.snapshot())
            copy.details shouldBe updated
            copy.history shouldBe person.history
            copy.pendingEvents.size shouldBe 0
            shouldThrow<IllegalStateException> { copy.revise(before, edit(1, "other")) }
            shouldThrow<IllegalArgumentException> { copy.revise(before, edit(2, "r1")) }
            val sameRequest = personalAction("r1").copy(requestId = Identifier("r1", use = IdentifierUse.USUAL))
            shouldThrow<IllegalArgumentException> { copy.revise(before, PersonEdit(2, sameRequest, reason)) }
            copy.details shouldBe updated
        }

        test("automated, backdated and mismatched history writes cannot mutate an identity") {
            val person = Person(id)
            val action = personalAction("review")
            shouldThrow<IllegalArgumentException> {
                PersonEdit(
                    1,
                    action.copy(actorType = ActorType.CONNECTOR),
                    reason,
                )
            }
            shouldThrow<IllegalArgumentException> {
                PersonEdit(1, action.copy(occurredAt = personalTime.plusSeconds(1)), reason)
            }
            person.setActive(false, edit(1))
            val state = person.snapshot()
            shouldThrow<IllegalStateException> { person.link(link, edit(2)) }
            val past = personalTime.minusSeconds(1)
            shouldThrow<IllegalArgumentException> {
                person.setActive(true, PersonEdit(2, action.copy(occurredAt = past, recordedAt = past), reason))
            }
            shouldThrow<IllegalArgumentException> { Person.restore(state.copy(active = true)) }
            shouldThrow<IllegalArgumentException> { Person.restore(state.copy(id = PersonId("elsewhere"))) }
            person.snapshot() shouldBe state
            person.setActive(true, edit(2))
            person.setActive(true, edit(3))
            person.active shouldBe true
            person.version shouldBe 3L
        }

        test("restoration cannot reinstate an unlinked chart or hide a reviewed link") {
            val person = Person(id)
            person.link(link, edit(1))
            shouldThrow<IllegalArgumentException> { Person.restore(person.snapshot().copy(links = immutableListOf())) }
            person.unlink(link.target, edit(2))
            shouldThrow<IllegalArgumentException> {
                Person.restore(person.snapshot().copy(links = immutableListOf(link)))
            }
            person.link(link, edit(3))
            person.changeAssurance(link.target, IdentityAssurance.LEVEL_3, edit(4))
            val restored = Person.restore(person.snapshot())
            restored.links.single().assurance shouldBe IdentityAssurance.LEVEL_3
            restored.history.last().version shouldBe restored.version
        }

        test("identifier retirement preserves issuer boundaries and prevents duplicate live values") {
            val person = Person(id)
            val identifier = Identifier("123", issuer, IdentifierUse.OFFICIAL)
            person.addIdentifier(identifier, edit(1))
            shouldThrow<IllegalArgumentException> { person.addIdentifier(identifier.copy(use = null), edit(2)) }
            person.addIdentifier(identifier.copy(system = Namespace("urn:example:second")), edit(2))
            person.retireIdentifier(identifier, edit(3))
            person.identifiers.first().use shouldBe IdentifierUse.OLD
            person.identifiers.first().isCurrentOn(day) shouldBe false
            person.identifiers.last().isCurrentOn(day) shouldBe true
            person.addIdentifier(identifier, edit(4))
            person.retireIdentifier(identifier, edit(5))
            Person.restore(person.snapshot()).version shouldBe 6L
            shouldThrow<IllegalArgumentException> { person.retireIdentifier(identifier, edit(6)) }
        }

        test("only distinct R4 identity targets are accepted and assurance changes require a linked target") {
            val person = Person(id)
            shouldThrow<IllegalArgumentException> { PersonLink(RecordLink(Organization::class, OrganizationId("x"))) }
            shouldThrow<IllegalArgumentException> { person.link(PersonLink(person.reference()), edit(1)) }
            shouldThrow<IllegalArgumentException> {
                Person(
                    id,
                    links = immutableListOf(link, link.copy(assurance = null)),
                )
            }
            person.link(link, edit(1))
            shouldThrow<IllegalArgumentException> { person.link(link, edit(2)) }
            person.changeAssurance(link.target, IdentityAssurance.LEVEL_4, edit(2))
            person.links.single().assurance shouldBe IdentityAssurance.LEVEL_4
            person.unlink(link.target, edit(3))
            person.links.size shouldBe 0
            person.history.last().target shouldBe patient.reference()
            shouldThrow<IllegalArgumentException> { person.unlink(link.target, edit(4)) }
            person.link(PersonLink(RecordLink(Person::class, PersonId("other"))), edit(4))
            person.version shouldBe 5L
        }

        test("display order preserves supplied text and dated use while selecting the highest-ranked valid contact") {
            val past = ClinicalPeriod(end = ClinicalTime.On(ClinicalDate(2025)))
            val old = PersonName(text = "Old", use = NameUse.OLD)
            val usual = PersonName(family = "Family", given = immutableListOf("Given", "Middle"), use = NameUse.USUAL)
            val display = usual.copy(text = "Original", use = NameUse.OFFICIAL)
            val email = ContactPoint(ContactSystem.EMAIL, "first@example.org", rank = 2)
            val details =
                PersonDetails(
                    names = immutableListOf(old, display, usual),
                    contacts =
                        immutableListOf(
                            email.copy(rank = 1, period = past),
                            email.copy(rank = 1, use = ContactUse.OLD),
                            email.copy(rank = null),
                            email,
                            email.copy(rank = 3),
                        ),
                    addresses = immutableListOf(Address(city = "Previous", period = past), Address(city = "Current")),
                )
            details.nameOn(day) shouldBe usual
            val alias = usual.copy(use = NameUse.NICKNAME)
            val fallback = usual.copy(use = null)
            details.copy(names = immutableListOf(alias, fallback)).nameOn(day) shouldBe fallback
            details.nameOn(day, NameUse.OLD) shouldBe old
            usual.display(NameOrder.GIVEN_FIRST) shouldBe "Given Middle Family"
            usual.display(NameOrder.FAMILY_FIRST) shouldBe "Family Given Middle"
            display.display(NameOrder.FAMILY_FIRST) shouldBe "Original"
            details.addressOn(day)?.city shouldBe "Current"
            details.contactOn(ContactSystem.EMAIL, day) shouldBe email
            details.contactOn(ContactSystem.PHONE, day) shouldBe null
            details.copy(names = immutableListOf(old)).nameOn(day) shouldBe null
        }

        test("clinical period accepts exact instants across offsets and respects partially known dates") {
            val window = ClinicalPeriod(ClinicalTime.At(at), ClinicalTime.At(at.plusHours(1)))
            window.includes(at.withOffsetSameInstant(ZoneOffset.ofHours(-5))) shouldBe true
            window.includes(at.minusNanos(1)) shouldBe false
            window.includes(at.plusHours(1)) shouldBe true
            window.includes(at.plusHours(1).plusNanos(1)) shouldBe false
            ClinicalPeriod(start = ClinicalTime.At(at)).includes(at.plusYears(1)) shouldBe true
            val month = ClinicalPeriod(ClinicalTime.On(ClinicalDate(2026, 3)), ClinicalTime.On(ClinicalDate(2026, 3)))
            month.includes(at) shouldBe true
            month.includes(at.plusMonths(1)) shouldBe false
            month.includes(LocalDate.of(2026, 2, 28)) shouldBe false
        }

        test("patient care team changes preserve old snapshots and lifecycle rejects backdated activation") {
            val chart = Patient(PatientId("subject"))
            val expired =
                PatientContact(
                    immutableListOf(term),
                    name = PersonName("Past"),
                    period = ClinicalPeriod(end = ClinicalTime.On(ClinicalDate(2025))),
                )
            val current = expired.copy(period = null, name = PersonName("Current"))
            val practitioner = CareProvider.Individual(PractitionerId("p"))
            val team =
                PatientCareTeam(immutableListOf(expired, current), immutableListOf(practitioner), OrganizationId("o"))
            val before = chart.careTeam
            val actor = personalAction("team")
            shouldThrow<IllegalArgumentException> {
                chart.updateCareTeam(
                    team,
                    actor.copy(actorType = ActorType.AI_JOB),
                )
            }
            shouldThrow<IllegalArgumentException> { team.copy(emergencyContacts = immutableListOf(current, current)) }
            chart.updateCareTeam(team, actor)
            chart.updateCareTeam(team, actor)
            before.emergencyContacts.size shouldBe 0
            chart.pendingEvents.size shouldBe 1
            chart.emergencyContactsOn(day) shouldBe immutableListOf(current)
            chart.generalPractitioners.single() shouldBe practitioner
            chart.managingOrganization shouldBe team.managingOrganization
            chart.deactivate(personalTime)
            shouldThrow<IllegalStateException> { chart.updateCareTeam(before, actor) }
            shouldThrow<IllegalArgumentException> {
                chart.reactivate(actor.copy(occurredAt = personalTime.minusSeconds(1)))
            }
            chart.reactivate(personalAction("activate")).aggregateId shouldBe chart.id
            chart.status shouldBe PatientStatus.ACTIVE
        }

        test("qualification and assignment validity respect the practitioner, organization role and period") {
            val practitioner = Practitioner(PractitionerId("pr"))
            val code = Code("qualified")
            val issued = CodeableConcept(immutableListOf(Coding(code, issuer)))
            val period = ClinicalPeriod(end = ClinicalTime.On(ClinicalDate(2026, 3)))
            val qualification = Qualification(issued, validDuring = period)
            val action = personalAction("credentials")
            practitioner.replaceQualifications(immutableListOf(qualification), action)
            practitioner.holdsQualificationOn(issuer, code, day) shouldBe true
            practitioner.holdsQualificationOn(issuer, code, day.plusMonths(1)) shouldBe false
            val role = PractitionerRole(PractitionerRoleId("assignment"), practitioner.id, null, period = period)
            role.isAssignedTo(practitioner, day) shouldBe true
            role.isAssignedTo(practitioner, day.plusYears(1)) shouldBe false
            role.isAssignedTo(Practitioner(PractitionerId("other")), day) shouldBe false
            practitioner.setActive(false, action)
            role.isAssignedTo(practitioner, day) shouldBe false
            practitioner.holdsQualificationOn(issuer, code, day) shouldBe false
            practitioner.holdsQualification(issuer, code) shouldBe true
            role.setActive(false, action)
            role.isCurrentOn(day) shouldBe false
        }

        test("household and chart relationships change independently and never reassign the chart") {
            val profile = personalProfile()
            val family = Family(FamilyId("family"), "Before", "Details")
            family.add(profile, term)
            family.rename("After")
            family.description shouldBe "Details"
            family.name shouldBe "After"
            family.changeRelationship(profile.memberId, null)
            family.members.single().relationship shouldBe null
            val related = RelatedPerson(RelatedPersonId("guardian"), patient.id, immutableListOf(term))
            val actor = personalAction("relation")
            shouldThrow<IllegalArgumentException> { related.reviseRelationships(immutableListOf(), actor) }
            val updated = CodeableConcept(text = "Parent")
            related.reviseRelationships(immutableListOf(updated), actor)
            related.relationships.single() shouldBe updated
            related.patientId shouldBe patient.id
            related.isCurrentOn(day) shouldBe true
            related.setActive(false, actor)
            related.isCurrentOn(day) shouldBe false
            shouldThrow<IllegalStateException> { related.reviseRelationships(immutableListOf(term), actor) }
        }

        test("rejected identity proposals clear the candidate and a cancelled split retains the canonical patient") {
            val identity = SourceIdentity(issuer, Identifier("source"), "exchange")
            val check = IdentityReconciliation(IdentityReconciliationId("match"), MemberId("m"), identity)
            check.propose(PatientId("wrong"), personalAction("1"), term)
            check.rejectCandidate(personalAction("2"), term)
            check.state shouldBe IdentityState.UNMATCHED
            check.linkedPatient shouldBe null
            check.propose(patient.id, personalAction("3"), term)
            check.confirm(personalAction("4"), term)
            val canonical = PatientId("canonical")
            check.mergeInto(canonical, personalAction("5"), term)
            check.requestSplit(personalAction("6"), term)
            check.cancelSplit(personalAction("7"), term)
            check.linkedPatient shouldBe canonical
            check.state shouldBe IdentityState.MERGED
            val event = check.pendingEvents.last() as IdentityDecisionRecorded
            event.decision shouldBe check.history.last()
            event.memberId shouldBe check.memberId
            check.requestSplit(personalAction("8"), term)
            check.confirmSplit(personalAction("9"), term)
            check.linkedPatient shouldBe patient.id
        }
    })
