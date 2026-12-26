package us.myong.openhealth.domain.service

import us.myong.openhealth.domain.model.ActionContext
import us.myong.openhealth.domain.model.AggregateRoot
import us.myong.openhealth.domain.model.Code
import us.myong.openhealth.domain.model.Id
import us.myong.openhealth.domain.model.ImmutableList
import us.myong.openhealth.domain.model.Patient
import us.myong.openhealth.domain.model.PatientStatus
import us.myong.openhealth.domain.model.Person
import us.myong.openhealth.domain.model.PersonDetailsApplied
import us.myong.openhealth.domain.model.PersonField
import us.myong.openhealth.domain.model.PersonReview
import us.myong.openhealth.domain.model.PersonRole
import us.myong.openhealth.domain.model.PersonalProfile
import us.myong.openhealth.domain.model.Practitioner
import us.myong.openhealth.domain.model.RecordLink
import us.myong.openhealth.domain.model.RecordVersion
import us.myong.openhealth.domain.model.RelatedPerson
import us.myong.openhealth.domain.model.reference
import java.time.OffsetDateTime

/** No transitive links or automatic propagation. The application authorizes access to both snapshots. */
public object PersonManagement {
    public fun review(
        person: Person,
        role: PersonRole,
        at: OffsetDateTime,
    ): PersonReview {
        check(person.active != false)
        require(
            person.history
                .lastOrNull()
                ?.edit
                ?.context
                ?.recordedAt
                ?.isAfter(at.toInstant()) != true,
        )
        val target = role.target(at)
        val linked = if (role is PersonalProfile) RecordLink(Patient::class, role.subject().patientId) else target
        require(person.links.any { it.target == linked }) { "A direct identity link is required" }
        val patientId =
            when (role) {
                is Patient -> role.id
                is PersonalProfile -> role.patientId
                is RelatedPerson -> role.patientId
                is Practitioner -> null
            }
        return PersonReview(
            RecordVersion(person.reference(), person.version),
            target,
            patientId,
            role.personDetails,
            person.details,
            at,
            (role as? PersonalProfile)?.activation,
        )
    }

    public fun apply(
        person: Person,
        role: PersonRole,
        review: PersonReview,
        fields: Set<PersonField>,
        context: ActionContext,
        reason: Code,
    ) {
        context.requireHuman()
        require(context.occurredAt >= review.reviewedAt.toInstant() && context.recordedAt >= context.occurredAt)
        val now = review(person, role, context.occurredAt.atOffset(review.reviewedAt.offset))
        check(now.source == review.source && now.target == review.target && now.patientId == review.patientId)
        check(now.profileActivation == review.profileActivation)
        check(now.current == review.current && now.proposed == review.proposed) { "Review is stale" }
        val selected = review.differences.filter { it in fields }
        require(selected.isNotEmpty() && selected.size == fields.size)
        val updated = review.current.withSelected(review.proposed, selected.toSet())

        fun <A : AggregateRoot<A>> approval(id: Id<A>) =
            PersonDetailsApplied(id, review.source, ImmutableList(selected), context, reason)

        when (role) {
            is Patient -> role.applyDetails(updated, approval(role.id))
            is PersonalProfile -> role.applyDetails(updated, approval(role.id))
            is RelatedPerson -> role.applyDetails(updated, approval(role.id))
            is Practitioner -> role.applyDetails(updated, approval(role.id))
        }
    }

    private fun PersonRole.target(at: OffsetDateTime): RecordLink<*> =
        when (this) {
            is Patient -> {
                check(status == null || status == PatientStatus.ACTIVE)
                reference()
            }
            is PersonalProfile -> {
                requireActiveSince(at.toInstant())
                reference()
            }
            is Practitioner -> {
                check(active != false)
                reference()
            }
            is RelatedPerson -> {
                check(active != false && period?.includes(at) != false)
                reference()
            }
        }
}
