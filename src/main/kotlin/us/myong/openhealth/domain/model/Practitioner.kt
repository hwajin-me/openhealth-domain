package us.myong.openhealth.domain.model

import java.time.LocalDate

public typealias PractitionerId = Id<Practitioner>

public data class Qualification(
    public val code: CodeableConcept,
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    public val issuer: OrganizationId? = null,
    public val validDuring: ClinicalPeriod? = null,
)

public class Practitioner(
    id: PractitionerId = PractitionerId(),
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    names: ImmutableList<PersonName> = immutableListOf(),
    contacts: ImmutableList<ContactPoint> = immutableListOf(),
    qualifications: ImmutableList<Qualification> = immutableListOf(),
    public val languages: ImmutableList<CodeableConcept> = immutableListOf(),
    active: Boolean? = null,
    birthDate: ClinicalDate? = null,
    gender: AdministrativeGender? = null,
    addresses: ImmutableList<Address> = immutableListOf(),
) : AggregateRoot<Practitioner>(id),
    PersonRole {
    override var personDetails: PersonDetails = PersonDetails(names, birthDate, gender, contacts, addresses)
        private set
    public val names: ImmutableList<PersonName> get() = personDetails.names
    public val contacts: ImmutableList<ContactPoint> get() = personDetails.contacts
    public val birthDate: ClinicalDate? get() = personDetails.birthDate
    public val gender: AdministrativeGender? get() = personDetails.gender
    public val addresses: ImmutableList<Address> get() = personDetails.addresses
    public var qualifications: ImmutableList<Qualification> = qualifications
        private set
    public var active: Boolean? = active
        private set

    public fun holdsQualification(
        system: Namespace,
        code: Code,
    ): Boolean = qualifications.any { it.code.contains(system, code) }

    public fun holdsQualificationOn(
        system: Namespace,
        code: Code,
        date: LocalDate,
    ): Boolean =
        active != false &&
            qualifications.any {
                it.code.contains(system, code) && it.validDuring?.includes(date) != false
            }

    public fun replaceQualifications(
        verified: ImmutableList<Qualification>,
        context: ActionContext,
    ) {
        check(active != false)
        context.requireHuman()
        require(verified.distinct().size == verified.size)
        if (qualifications == verified) return
        qualifications = verified
        record(PractitionerQualificationsChanged(id, context))
    }

    public fun setActive(
        active: Boolean,
        context: ActionContext,
    ) {
        context.requireHuman()
        if (this.active == active) return
        this.active = active
        record(DirectoryActivityChanged(id, active, context))
    }

    internal fun applyDetails(
        details: PersonDetails,
        approval: PersonDetailsApplied<Practitioner>,
    ) {
        personDetails = details
        record(approval)
    }
}

public data class PractitionerQualificationsChanged(
    override val aggregateId: PractitionerId,
    public val context: ActionContext,
) : DomainEvent<Practitioner>
