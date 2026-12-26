package us.myong.openhealth.domain.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.model.ActorType
import us.myong.openhealth.domain.model.Address
import us.myong.openhealth.domain.model.AdministrativeGender
import us.myong.openhealth.domain.model.ClinicalDate
import us.myong.openhealth.domain.model.ClinicalPeriod
import us.myong.openhealth.domain.model.ClinicalTime
import us.myong.openhealth.domain.model.Code
import us.myong.openhealth.domain.model.CodeableConcept
import us.myong.openhealth.domain.model.ContactPoint
import us.myong.openhealth.domain.model.ContactSystem
import us.myong.openhealth.domain.model.ContactUse
import us.myong.openhealth.domain.model.Demographics
import us.myong.openhealth.domain.model.Identifier
import us.myong.openhealth.domain.model.IdentifierUse
import us.myong.openhealth.domain.model.IdentityAssurance
import us.myong.openhealth.domain.model.ImmutableList
import us.myong.openhealth.domain.model.Namespace
import us.myong.openhealth.domain.model.Patient
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.PatientStatus
import us.myong.openhealth.domain.model.Person
import us.myong.openhealth.domain.model.PersonDetails
import us.myong.openhealth.domain.model.PersonDetailsApplied
import us.myong.openhealth.domain.model.PersonEdit
import us.myong.openhealth.domain.model.PersonField
import us.myong.openhealth.domain.model.PersonId
import us.myong.openhealth.domain.model.PersonLink
import us.myong.openhealth.domain.model.PersonName
import us.myong.openhealth.domain.model.Practitioner
import us.myong.openhealth.domain.model.PractitionerId
import us.myong.openhealth.domain.model.RecordLink
import us.myong.openhealth.domain.model.RelatedPerson
import us.myong.openhealth.domain.model.RelatedPersonId
import us.myong.openhealth.domain.model.VitalStatus
import us.myong.openhealth.domain.model.immutableListOf
import us.myong.openhealth.domain.model.personalAction
import us.myong.openhealth.domain.model.personalProfile
import us.myong.openhealth.domain.model.personalTime
import us.myong.openhealth.domain.model.reference
import java.time.ZoneOffset

class PersonManagementTest :
    FunSpec({
        val at = personalTime.atOffset(ZoneOffset.ofHours(9))
        val context = personalAction("approved")
        val reason = Code("checked")
        val issuer = Namespace("urn:example:authority")
        val sample = Identifier("match", issuer)
        val phone = ContactPoint(ContactSystem.PHONE, "000", ContactUse.MOBILE)
        val fields = setOf(PersonField.NAMES)
        val patientId = PatientId("example")
        val relation = CodeableConcept(text = "Parent")

        fun person(vararg targets: RecordLink<*>) =
            Person(
                PersonId("p"),
                identifiers = immutableListOf(sample),
                names = immutableListOf(PersonName(text = "Updated")),
                birthDate = ClinicalDate(1990, 2),
                gender = AdministrativeGender.OTHER,
                contacts = immutableListOf(phone),
                addresses = immutableListOf(Address(city = "Example")),
                links = ImmutableList(targets.map { PersonLink(it, IdentityAssurance.LEVEL_2) }),
            )

        test("a reviewed patient update preserves chart-specific values and emits a field-only audit") {
            val original =
                Demographics(
                    names = immutableListOf(PersonName("Previous")),
                    contacts = immutableListOf(ContactPoint(ContactSystem.PHONE, "111", ContactUse.WORK)),
                    vitalStatus = VitalStatus.Alive,
                    maritalStatus = CodeableConcept(text = "Declared"),
                )
            val chartId = Identifier("local-chart")
            val patient = Patient(patientId, original, immutableListOf(chartId))
            val source = person(patient.reference())
            val review = PersonManagement.review(source, patient, at)
            review.differences.size shouldBe 5
            val selected = setOf(PersonField.NAMES, PersonField.BIRTH_DATE, PersonField.ADDRESSES)
            PersonManagement.apply(source, patient, review, selected, context, reason)
            val expected =
                original.copy(
                    names = source.names,
                    birthDate = source.birthDate,
                    addresses = source.addresses,
                )
            patient.demographics shouldBe expected
            patient.identifiers.single() shouldBe chartId
            patient.personDetails.contacts shouldBe original.contacts
            val event = patient.pendingEvents.single() as PersonDetailsApplied<*>
            event.fields.toSet() shouldBe selected
            event.source shouldBe review.source
            event.context shouldBe context
            event.reason shouldBe reason
            source.pendingEvents.size shouldBe 0
            shouldThrow<IllegalStateException> {
                PersonManagement.apply(source, patient, review, selected, context, reason)
            }
        }

        test("links must be direct and an approval belongs to a single active target") {
            val chart = Patient(patientId)
            val other = Patient(PatientId("another"))
            val unrelated = person(person(chart.reference()).reference().copy(id = PersonId("different")))
            shouldThrow<IllegalArgumentException> { PersonManagement.review(unrelated, chart, at) }
            val source = person(chart.reference(), other.reference())
            val review = PersonManagement.review(source, chart, at)
            shouldThrow<IllegalStateException> {
                PersonManagement.apply(
                    source,
                    other,
                    review,
                    fields,
                    context,
                    reason,
                )
            }
            shouldThrow<IllegalArgumentException> {
                PersonManagement.apply(
                    source,
                    chart,
                    review,
                    fields,
                    context.copy(actorType = ActorType.AI_JOB),
                    reason,
                )
            }
            shouldThrow<IllegalArgumentException> {
                PersonManagement.apply(source, chart, review, emptySet(), context, reason)
            }
            chart.deactivate(personalTime)
            shouldThrow<IllegalStateException> {
                PersonManagement.apply(
                    source,
                    chart,
                    review,
                    fields,
                    context,
                    reason,
                )
            }
            chart.status shouldBe PatientStatus.INACTIVE
            other.personDetails shouldBe PersonDetails()
        }

        test("a source change or concurrent role edit invalidates a pending comparison") {
            val chart = Patient(patientId)
            val source = person(chart.reference())
            val first = PersonManagement.review(source, chart, at)
            source.changeAssurance(chart.reference(), IdentityAssurance.LEVEL_3, PersonEdit(1, context, reason))
            shouldThrow<IllegalStateException> { PersonManagement.apply(source, chart, first, fields, context, reason) }
            val next = PersonManagement.review(source, chart, at)
            chart.updateDemographics(Demographics(gender = AdministrativeGender.UNKNOWN))
            shouldThrow<IllegalStateException> { PersonManagement.apply(source, chart, next, fields, context, reason) }
            chart.personDetails.names.size shouldBe 0
            chart.pendingEvents.size shouldBe 0
        }

        test("no missing field, unknown gender or less precise birth date can silently replace a known value") {
            val original =
                Demographics(
                    birthDate = ClinicalDate(1990, 2, 15),
                    gender = AdministrativeGender.FEMALE,
                    names = immutableListOf(PersonName("Known")),
                    contacts = immutableListOf(phone),
                )
            val chart = Patient(patientId, original)
            val source =
                Person(
                    PersonId("partial"),
                    birthDate = ClinicalDate(1990, 2),
                    gender = AdministrativeGender.UNKNOWN,
                    links = immutableListOf(PersonLink(chart.reference())),
                )
            val review = PersonManagement.review(source, chart, at)
            review.differences.forEach {
                shouldThrow<IllegalArgumentException> {
                    PersonManagement.apply(source, chart, review, setOf(it), context, reason)
                }
            }
            chart.demographics shouldBe original
            chart.pendingEvents.size shouldBe 0
        }

        test("a date conflicting with vital status rejects the entire change and its audit event") {
            val death = VitalStatus.Deceased(ClinicalTime.On(ClinicalDate(1989)))
            val chart = Patient(patientId, Demographics(vitalStatus = death))
            val source = person(chart.reference())
            val review = PersonManagement.review(source, chart, at)
            shouldThrow<IllegalArgumentException> {
                PersonManagement.apply(source, chart, review, fields + PersonField.BIRTH_DATE, context, reason)
            }
            chart.demographics shouldBe Demographics(vitalStatus = death)
            chart.pendingEvents.size shouldBe 0
        }

        test("a personal profile uses its own linked chart and retains the member nickname and local notes") {
            val profile = personalProfile()
            profile.revise(profile.details.copy(notes = "Private journal", locale = "ko-KR"))
            val original = profile.details
            val chart = Patient(profile.subject().patientId)
            val source = person(chart.reference())
            val compare = PersonManagement.review(source, profile, at)
            profile.setActive(false, personalTime)
            profile.setActive(true, personalTime)
            shouldThrow<IllegalStateException> {
                PersonManagement.apply(source, profile, compare, fields, context, reason)
            }
            val review = PersonManagement.review(source, profile, at)
            PersonManagement.apply(source, profile, review, review.differences.toSet(), context, reason)
            profile.details.nickname shouldBe original.nickname
            profile.details.notes shouldBe original.notes
            profile.details.locale shouldBe "ko-KR"
            profile.personDetails shouldBe source.details
            chart.personDetails shouldBe PersonDetails()
            shouldThrow<IllegalArgumentException> { PersonManagement.review(source, personalProfile("other"), at) }
            shouldThrow<IllegalStateException> { PersonManagement.review(source, personalProfile(linked = false), at) }
        }

        test("practitioner and related-person changes are independent of the patient's chart") {
            val practitioner = Practitioner(PractitionerId("worker"))
            val related = RelatedPerson(RelatedPersonId("parent"), patientId, immutableListOf(relation))
            val source = person(practitioner.reference(), related.reference())
            val review = PersonManagement.review(source, practitioner, at)
            PersonManagement.apply(source, practitioner, review, review.differences.toSet(), context, reason)
            practitioner.birthDate shouldBe source.birthDate
            practitioner.gender shouldBe source.gender
            practitioner.contacts shouldBe source.contacts
            practitioner.names shouldBe source.names
            practitioner.addresses shouldBe source.addresses
            related.names.size shouldBe 0
            val next = PersonManagement.review(source, related, at)
            PersonManagement.apply(source, related, next, next.differences.toSet(), context, reason)
            related.birthDate shouldBe source.birthDate
            related.gender shouldBe source.gender
            related.contacts shouldBe source.contacts
            related.names shouldBe source.names
            related.addresses shouldBe source.addresses
            related.patientId shouldBe patientId
            shouldThrow<IllegalArgumentException> { PersonManagement.review(source, Patient(patientId), at) }
        }

        test("a relationship ending during review cannot be used later the same day") {
            val end = at.plusMinutes(1)
            val related =
                RelatedPerson(
                    RelatedPersonId("parent"),
                    patientId,
                    immutableListOf(relation),
                    period = ClinicalPeriod(end = ClinicalTime.At(end)),
                )
            val source = person(related.reference())
            val review = PersonManagement.review(source, related, at)
            val later = end.toInstant().plusSeconds(1)
            val action = context.copy(occurredAt = later, recordedAt = later)
            shouldThrow<IllegalStateException> {
                PersonManagement.apply(
                    source,
                    related,
                    review,
                    fields,
                    action,
                    reason,
                )
            }
            related.pendingEvents.size shouldBe 0
        }

        test("identity matching retains ambiguous candidates and flags conflicting birth dates and known genders") {
            fun record(
                key: String,
                value: Identifier = sample,
                active: Boolean? = null,
            ) = Person(
                PersonId(key),
                immutableListOf(value),
                birthDate = ClinicalDate(1990, 3, 1),
                gender = AdministrativeGender.MALE,
                active = active,
            )
            val records =
                listOf(
                    person(),
                    record("other"),
                    record("inactive", active = false),
                    record("elsewhere", sample.copy(system = Namespace("urn:example:other"))),
                    record("retired", sample.copy(use = IdentifierUse.OLD)),
                    record("expired", sample.copy(period = ClinicalPeriod(end = ClinicalTime.On(ClinicalDate(2025))))),
                )
            val reported = PersonDetails(birthDate = ClinicalDate(1990, 2, 15), gender = AdministrativeGender.OTHER)
            val day = at.toLocalDate()
            val matches = PersonMatching.candidates(records, sample, reported, day)
            matches.map { it.personId } shouldBe listOf(PersonId("p"), PersonId("other"))
            matches.first().conflicts.size shouldBe 0
            matches.last().conflicts.toSet() shouldBe setOf(PersonField.BIRTH_DATE, PersonField.GENDER)
            val partial = PersonDetails(birthDate = ClinicalDate(1990), gender = AdministrativeGender.UNKNOWN)
            PersonMatching.candidates(records, sample, partial, day).all { it.conflicts.isEmpty() } shouldBe true
            shouldThrow<IllegalArgumentException> {
                PersonMatching.candidates(
                    records,
                    Identifier("match"),
                    partial,
                    day,
                )
            }
            records.all { it.pendingEvents.isEmpty() } shouldBe true
        }
    })
