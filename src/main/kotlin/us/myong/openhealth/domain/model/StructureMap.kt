package us.myong.openhealth.domain.model

public typealias StructureMapId = Id<StructureMap>

public data class MappingGroup(
    public val name: Code,
    public val source: Canonical,
    public val target: Canonical,
    public val rules: ImmutableList<Code>,
) {
    init {
        require(rules.isNotEmpty())
    }
}

public class StructureMap(
    id: StructureMapId = StructureMapId(),
    public val publication: Publication,
    public val groups: ImmutableList<MappingGroup>,
    public val imports: ImmutableList<Canonical> = immutableListOf(),
) : AggregateRoot<StructureMap>(id) {
    init {
        require(groups.isNotEmpty())
        require(groups.distinctBy { it.name }.size == groups.size)
    }
}
