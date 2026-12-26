package us.myong.openhealth.domain.model

public typealias PersonId = Id<Person>

public enum class IdentityAssurance { LEVEL_1, LEVEL_2, LEVEL_3, LEVEL_4 }

private fun RecordLink<*>.requirePersonTarget() {
    require(type in setOf(Patient::class, Practitioner::class, RelatedPerson::class, Person::class))
}

public data class PersonLink(
    public val target: RecordLink<*>,
    public val assurance: IdentityAssurance? = null,
) {
    init {
        target.requirePersonTarget()
    }
}

/** A reviewed change to the shared identity. A role keeps its own identifiers and clinical data. */
public data class PersonEdit(
    public val expectedVersion: Long,
    public val context: ActionContext,
    public val reason: Code,
) {
    init {
        require(expectedVersion > 0)
        context.requireHuman()
        require(context.occurredAt <= context.recordedAt)
    }
}

public enum class PersonChange {
    DETAILS_UPDATED,
    IDENTIFIER_ADDED,
    IDENTIFIER_RETIRED,
    ROLE_LINKED,
    ASSURANCE_CHANGED,
    ROLE_UNLINKED,
    ACTIVATED,
    DEACTIVATED,
}

public data class PersonRevised(
    override val aggregateId: PersonId,
    public val version: Long,
    public val change: PersonChange,
    public val edit: PersonEdit,
    public val fields: ImmutableList<PersonField> = immutableListOf(),
    public val target: RecordLink<*>? = null,
) : DomainEvent<Person> {
    init {
        require(version > 1 && edit.expectedVersion == version - 1)
        require((change == PersonChange.DETAILS_UPDATED) == fields.isNotEmpty())
        require(fields.distinct().size == fields.size)
        val linkChanges = setOf(PersonChange.ROLE_LINKED, PersonChange.ROLE_UNLINKED, PersonChange.ASSURANCE_CHANGED)
        require((change in linkChanges) == (target != null))
        if (target != null) {
            target.requirePersonTarget()
            require(target != RecordLink(Person::class, aggregateId))
        }
    }
}

public data class PersonSnapshot(
    public val id: PersonId,
    public val details: PersonDetails,
    public val identifiers: ImmutableList<Identifier>,
    public val active: Boolean?,
    public val links: ImmutableList<PersonLink>,
    public val history: ImmutableList<PersonRevised>,
)

public class Person(
    id: PersonId = PersonId(),
    identifiers: ImmutableList<Identifier> = immutableListOf(),
    names: ImmutableList<PersonName> = immutableListOf(),
    birthDate: ClinicalDate? = null,
    gender: AdministrativeGender? = null,
    contacts: ImmutableList<ContactPoint> = immutableListOf(),
    addresses: ImmutableList<Address> = immutableListOf(),
    active: Boolean? = null,
    links: ImmutableList<PersonLink> = immutableListOf(),
    history: ImmutableList<PersonRevised> = immutableListOf(),
) : AggregateRoot<Person>(id) {
    public var details: PersonDetails = PersonDetails(names, birthDate, gender, contacts, addresses)
        private set
    public val names: ImmutableList<PersonName> get() = details.names
    public val birthDate: ClinicalDate? get() = details.birthDate
    public val gender: AdministrativeGender? get() = details.gender
    public val contacts: ImmutableList<ContactPoint> get() = details.contacts
    public val addresses: ImmutableList<Address> get() = details.addresses
    public var identifiers: ImmutableList<Identifier> = identifiers
        private set
    public var active: Boolean? = active
        private set
    public var links: ImmutableList<PersonLink> = links
        private set
    public var history: ImmutableList<PersonRevised> = history
        private set
    public val version: Long get() = history.size + 1L

    public fun snapshot(): PersonSnapshot = PersonSnapshot(id, details, identifiers, active, links, history)

    public companion object {
        public fun restore(snapshot: PersonSnapshot): Person =
            with(snapshot) {
                Person(
                    id,
                    identifiers,
                    details.names,
                    details.birthDate,
                    details.gender,
                    details.contacts,
                    details.addresses,
                    active,
                    links,
                    history,
                )
            }
    }

    init {
        require(links.none { it.target == reference() })
        require(links.distinctBy { it.target }.size == links.size)
        require(identifiers.distinct().size == identifiers.size)
        require(
            history
                .distinctBy {
                    it.edit.context.requestId
                        .run { system to value }
                }.size == history.size,
        )
        val membership = mutableMapOf<RecordLink<*>, Boolean>()
        var activity: Boolean? = null
        history.forEachIndexed { index, item ->
            require(item.aggregateId == id && item.version == index + 2L)
            if (index > 0) require(item.edit.context.recordedAt >= history[index - 1].edit.context.recordedAt)
            require(activity != false || item.change == PersonChange.ACTIVATED)
            when (item.change) {
                PersonChange.ACTIVATED -> {
                    require(activity != true)
                    activity = true
                }
                PersonChange.DEACTIVATED -> activity = false
                else -> Unit
            }
            item.target?.let { target ->
                val linking = item.change == PersonChange.ROLE_LINKED
                require(membership[target] != linking)
                membership[target] = item.change != PersonChange.ROLE_UNLINKED
            }
        }
        if (activity != null) require(active == activity)
        val targets = links.map { it.target }.toSet()
        require(membership.all { (target, linked) -> linked == (target in targets) })
    }

    public fun revise(
        replacement: PersonDetails,
        edit: PersonEdit,
    ) {
        validate(edit)
        val fields = details.differences(replacement)
        if (fields.isEmpty()) return
        details = replacement
        commit(PersonChange.DETAILS_UPDATED, edit, fields)
    }

    public fun addIdentifier(
        identifier: Identifier,
        edit: PersonEdit,
    ) {
        validate(edit)
        require(identifier.use != IdentifierUse.OLD)
        require(identifiers.none { it.use != IdentifierUse.OLD && it.sameValue(identifier) })
        identifiers = ImmutableList(identifiers + identifier)
        commit(PersonChange.IDENTIFIER_ADDED, edit)
    }

    public fun retireIdentifier(
        identifier: Identifier,
        edit: PersonEdit,
    ) {
        validate(edit)
        require(identifier.use != IdentifierUse.OLD && identifiers.count { it == identifier } == 1)
        identifiers =
            ImmutableList(identifiers.map { if (it == identifier) it.copy(use = IdentifierUse.OLD) else it }.distinct())
        commit(PersonChange.IDENTIFIER_RETIRED, edit)
    }

    public fun link(
        link: PersonLink,
        edit: PersonEdit,
    ) {
        validate(edit)
        require(link.target != reference() && links.none { it.target == link.target })
        links = ImmutableList(links + link)
        commit(PersonChange.ROLE_LINKED, edit, target = link.target)
    }

    public fun changeAssurance(
        target: RecordLink<*>,
        assurance: IdentityAssurance,
        edit: PersonEdit,
    ) {
        validate(edit)
        val current = requireNotNull(links.singleOrNull { it.target == target })
        if (current.assurance == assurance) return
        links = ImmutableList(links.map { if (it == current) it.copy(assurance = assurance) else it })
        commit(PersonChange.ASSURANCE_CHANGED, edit, target = target)
    }

    public fun unlink(
        target: RecordLink<*>,
        edit: PersonEdit,
    ) {
        validate(edit)
        require(links.any { it.target == target })
        links = ImmutableList(links.filterNot { it.target == target })
        commit(PersonChange.ROLE_UNLINKED, edit, target = target)
    }

    public fun setActive(
        active: Boolean,
        edit: PersonEdit,
    ) {
        validate(edit, allowInactive = true)
        if (active == this.active) return
        this.active = active
        commit(if (active) PersonChange.ACTIVATED else PersonChange.DEACTIVATED, edit)
    }

    private fun validate(
        edit: PersonEdit,
        allowInactive: Boolean = false,
    ) {
        check(allowInactive || active != false)
        check(version == edit.expectedVersion) { "Stale person version" }
        require(
            history.none {
                it.edit.context.requestId
                    .sameValue(edit.context.requestId)
            },
        )
        require(
            history
                .lastOrNull()
                ?.edit
                ?.context
                ?.recordedAt
                ?.isAfter(edit.context.recordedAt) != true,
        )
    }

    private fun commit(
        change: PersonChange,
        edit: PersonEdit,
        fields: ImmutableList<PersonField> = immutableListOf(),
        target: RecordLink<*>? = null,
    ) {
        val revision = PersonRevised(id, version + 1, change, edit, fields, target)
        history = ImmutableList(history + revision)
        record(revision)
    }
}
