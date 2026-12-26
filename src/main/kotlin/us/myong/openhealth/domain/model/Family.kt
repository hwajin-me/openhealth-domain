package us.myong.openhealth.domain.model

public typealias FamilyId = Id<Family>

public data class FamilyMember(
    public val memberId: MemberId,
    public val relationship: CodeableConcept? = null,
)

/** Display order is explicit. Neither membership nor relationship authorizes access to a chart. */
public class Family(
    id: FamilyId = FamilyId(),
    name: String,
    description: String? = null,
) : AggregateRoot<Family>(id) {
    public var name: String = name
        private set
    public var description: String? = description
        private set

    init {
        validate(name, description)
    }

    private fun validate(
        name: String,
        description: String?,
    ) {
        require(name.isNotBlank() && name.length <= 100)
        require(description == null || description.isNotBlank())
    }

    public fun rename(
        name: String,
        description: String? = this.description,
    ) {
        validate(name, description)
        this.name = name
        this.description = description
    }

    public var members: ImmutableList<FamilyMember> = immutableListOf()
        private set

    public fun add(
        profile: PersonalProfile,
        relationship: CodeableConcept? = null,
    ) {
        require(profile.active && members.none { it.memberId == profile.memberId })
        members = ImmutableList(members + FamilyMember(profile.memberId, relationship))
    }

    public fun arrange(order: List<MemberId>) {
        val current = members.associateBy { it.memberId }
        require(order.size == members.size && order.toSet() == current.keys)
        members = ImmutableList(order.map(current::getValue))
    }

    public fun changeRelationship(
        memberId: MemberId,
        relationship: CodeableConcept?,
    ) {
        require(members.any { it.memberId == memberId })
        members =
            ImmutableList(members.map { if (it.memberId == memberId) it.copy(relationship = relationship) else it })
    }

    public fun remove(memberId: MemberId) {
        require(members.any { it.memberId == memberId })
        members = ImmutableList(members.filterNot { it.memberId == memberId })
    }
}
