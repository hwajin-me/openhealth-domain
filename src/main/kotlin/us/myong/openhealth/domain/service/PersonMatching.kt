package us.myong.openhealth.domain.service

import us.myong.openhealth.domain.model.AdministrativeGender
import us.myong.openhealth.domain.model.Identifier
import us.myong.openhealth.domain.model.ImmutableList
import us.myong.openhealth.domain.model.Person
import us.myong.openhealth.domain.model.PersonDetails
import us.myong.openhealth.domain.model.PersonField
import us.myong.openhealth.domain.model.PersonId
import us.myong.openhealth.domain.model.isCurrentOn
import us.myong.openhealth.domain.model.sameValue
import java.time.LocalDate

public data class PersonCandidate(
    public val personId: PersonId,
    public val conflicts: ImmutableList<PersonField>,
)

/** Search narrows the review list. Even a single candidate still needs an identity decision. */
public object PersonMatching {
    public fun candidates(
        records: Collection<Person>,
        identifier: Identifier,
        reported: PersonDetails,
        on: LocalDate,
    ): ImmutableList<PersonCandidate> {
        require(identifier.system != null && identifier.isCurrentOn(on))
        require(records.distinctBy { it.id }.size == records.size)
        val matches =
            records.filter { person ->
                person.active != false && person.identifiers.any { it.isCurrentOn(on) && it.sameValue(identifier) }
            }
        return ImmutableList(matches.map { PersonCandidate(it.id, conflicts(it.details, reported)) })
    }

    private fun conflicts(
        known: PersonDetails,
        reported: PersonDetails,
    ): ImmutableList<PersonField> {
        val current = known.birthDate
        val supplied = reported.birthDate
        val fields = mutableListOf<PersonField>()
        if (current != null && supplied != null) {
            if (supplied.latest < current.earliest ||
                supplied.earliest > current.latest
            ) {
                fields += PersonField.BIRTH_DATE
            }
        }
        val genders = listOfNotNull(known.gender, reported.gender).filterNot { it == AdministrativeGender.UNKNOWN }
        if (genders.distinct().size > 1) fields += PersonField.GENDER
        return ImmutableList(fields)
    }
}
