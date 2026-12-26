package us.myong.openhealth.domain.model

public typealias GroupId = Id<Group>

public enum class GroupType { PERSON, ANIMAL, PRACTITIONER, DEVICE, MEDICATION, SUBSTANCE }

public data class GroupMember(
    public val entity: RecordLink<*>,
    public val period: ClinicalPeriod? = null,
    public val inactive: Boolean? = null,
)

public class Group(
    id: GroupId = GroupId(),
    public val type: GroupType,
    public val actual: Boolean,
    public val name: String? = null,
    public val code: CodeableConcept? = null,
    public val active: Boolean? = null,
    public val members: ImmutableList<GroupMember> = immutableListOf(),
    public val characteristics: ImmutableList<CodeableConcept> = immutableListOf(),
    public val managingEntity: OrganizationId? = null,
) : AggregateRoot<Group>(id) {
    init {
        require(name == null || name.isNotBlank())
        require(actual || members.isEmpty())
        require(members.distinctBy { it.entity }.size == members.size)
    }
}
