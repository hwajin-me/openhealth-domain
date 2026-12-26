package us.myong.openhealth.domain.model

import java.time.LocalDate

public enum class NameOrder { GIVEN_FIRST, FAMILY_FIRST }

public enum class PersonField { NAMES, BIRTH_DATE, GENDER, CONTACTS, ADDRESSES }

/** Only the demographics shared by a person and their roles. Clinical facts stay on the chart. */
public data class PersonDetails(
    public val names: ImmutableList<PersonName> = immutableListOf(),
    public val birthDate: ClinicalDate? = null,
    public val gender: AdministrativeGender? = null,
    public val contacts: ImmutableList<ContactPoint> = immutableListOf(),
    public val addresses: ImmutableList<Address> = immutableListOf(),
) {
    public fun nameOn(
        date: LocalDate,
        use: NameUse? = null,
    ): PersonName? {
        val available = names.filter { it.period?.includes(date) != false }
        if (use != null) return available.firstOrNull { it.use == use }
        return available.filter { it.use != NameUse.OLD && it.use != NameUse.MAIDEN }.minByOrNull {
            when (it.use) {
                NameUse.USUAL -> 0
                NameUse.OFFICIAL -> 1
                null -> 2
                else -> 3
            }
        }
    }

    public fun contactOn(
        system: ContactSystem,
        date: LocalDate,
    ): ContactPoint? = contacts.preferredContact(system, date)

    public fun addressOn(
        date: LocalDate,
        use: AddressUse? = null,
    ): Address? =
        addresses.firstOrNull {
            it.period?.includes(date) != false && if (use == null) it.use != AddressUse.OLD else it.use == use
        }

    public fun differences(other: PersonDetails): ImmutableList<PersonField> =
        ImmutableList(
            buildList {
                if (names != other.names) add(PersonField.NAMES)
                if (birthDate != other.birthDate) add(PersonField.BIRTH_DATE)
                if (gender != other.gender) add(PersonField.GENDER)
                if (contacts != other.contacts) add(PersonField.CONTACTS)
                if (addresses != other.addresses) add(PersonField.ADDRESSES)
            },
        )

    internal fun withSelected(
        source: PersonDetails,
        fields: Set<PersonField>,
    ): PersonDetails {
        if (PersonField.NAMES in fields) require(source.names.isNotEmpty())
        if (PersonField.CONTACTS in fields) require(source.contacts.isNotEmpty())
        if (PersonField.ADDRESSES in fields) require(source.addresses.isNotEmpty())
        if (PersonField.BIRTH_DATE in fields) {
            val date = requireNotNull(source.birthDate)
            require(birthDate?.day == null || date.day != null)
            require(birthDate?.month == null || date.month != null)
        }
        if (PersonField.GENDER in fields) {
            val value = requireNotNull(source.gender)
            require(gender == null || value != AdministrativeGender.UNKNOWN)
        }
        return copy(
            names = if (PersonField.NAMES in fields) source.names else names,
            birthDate = if (PersonField.BIRTH_DATE in fields) source.birthDate else birthDate,
            gender = if (PersonField.GENDER in fields) source.gender else gender,
            contacts = if (PersonField.CONTACTS in fields) source.contacts else contacts,
            addresses = if (PersonField.ADDRESSES in fields) source.addresses else addresses,
        )
    }
}

public sealed interface PersonRole {
    public val personDetails: PersonDetails
}

public fun List<ContactPoint>.preferredContact(
    system: ContactSystem,
    date: LocalDate,
): ContactPoint? =
    filter { it.system == system && it.use != ContactUse.OLD && it.period?.includes(date) != false }
        .minWithOrNull(compareBy<ContactPoint> { it.rank == null }.thenBy { it.rank })

public fun Identifier.isCurrentOn(date: LocalDate): Boolean =
    use != IdentifierUse.OLD && period?.includes(date) != false

internal fun Identifier.sameValue(other: Identifier): Boolean = system == other.system && value == other.value
