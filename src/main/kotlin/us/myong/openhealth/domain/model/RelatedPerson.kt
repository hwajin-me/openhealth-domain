package us.myong.openhealth.domain.model

import java.time.LocalDate

public typealias RelatedPersonId = Id<RelatedPerson>

public class RelatedPerson(
    id: RelatedPersonId = RelatedPersonId(),
    public val patientId: PatientId,
    relationships: ImmutableList<CodeableConcept>,
    names: ImmutableList<PersonName> = immutableListOf(),
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    contacts: ImmutableList<ContactPoint> = immutableListOf(),
    birthDate: ClinicalDate? = null,
    active: Boolean? = null,
    public val period: ClinicalPeriod? = null,
    addresses: ImmutableList<Address> = immutableListOf(),
    gender: AdministrativeGender? = null,
) : AggregateRoot<RelatedPerson>(id),
    PersonRole {
    init {
        require(relationships.isNotEmpty())
    }

    override var personDetails: PersonDetails = PersonDetails(names, birthDate, gender, contacts, addresses)
        private set
    public val names: ImmutableList<PersonName> get() = personDetails.names
    public val contacts: ImmutableList<ContactPoint> get() = personDetails.contacts
    public val birthDate: ClinicalDate? get() = personDetails.birthDate
    public val gender: AdministrativeGender? get() = personDetails.gender
    public val addresses: ImmutableList<Address> get() = personDetails.addresses
    public var active: Boolean? = active
        private set
    public var relationships: ImmutableList<CodeableConcept> = relationships
        private set

    public fun isCurrentOn(date: LocalDate): Boolean = active != false && period?.includes(date) != false

    public fun reviseRelationships(
        relationships: ImmutableList<CodeableConcept>,
        context: ActionContext,
    ) {
        check(active != false)
        context.requireHuman()
        require(relationships.isNotEmpty() && relationships.distinct().size == relationships.size)
        if (relationships == this.relationships) return
        this.relationships = relationships
        record(PatientRelationshipsChanged(id, patientId, context))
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
        approval: PersonDetailsApplied<RelatedPerson>,
    ) {
        personDetails = details
        record(approval)
    }
}

public data class PatientRelationshipsChanged(
    override val aggregateId: RelatedPersonId,
    public val patientId: PatientId,
    public val context: ActionContext,
) : DomainEvent<RelatedPerson>
