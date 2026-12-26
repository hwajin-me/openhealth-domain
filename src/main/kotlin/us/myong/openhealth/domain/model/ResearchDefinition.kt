package us.myong.openhealth.domain.model

public typealias ResearchDefinitionId = Id<ResearchDefinition>

public class ResearchDefinition(
    id: ResearchDefinitionId = ResearchDefinitionId(),
    public val publication: Publication,
    public val population: Canonical,
    public val exposure: Canonical? = null,
    public val alternative: Canonical? = null,
    public val outcome: Canonical? = null,
    public val libraries: ImmutableList<Canonical> = immutableListOf(),
) : AggregateRoot<ResearchDefinition>(id)
