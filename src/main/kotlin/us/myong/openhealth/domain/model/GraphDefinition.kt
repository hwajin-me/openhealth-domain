package us.myong.openhealth.domain.model

public typealias GraphDefinitionId = Id<GraphDefinition>

public data class GraphLink(
    public val path: Code,
    public val target: Code,
    public val profile: Canonical? = null,
) {
    public val targetType: R4ResourceType = requireNotNull(R4ResourceType.from(target))
}

public class GraphDefinition(
    id: GraphDefinitionId = GraphDefinitionId(),
    public val publication: Publication,
    public val start: Code,
    public val profile: Canonical? = null,
    public val links: ImmutableList<GraphLink> = immutableListOf(),
) : AggregateRoot<GraphDefinition>(id) {
    public val startType: R4ResourceType = requireNotNull(R4ResourceType.from(start))
}
