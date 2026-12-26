package us.myong.openhealth.domain.model

public typealias SubstanceProteinId = Id<SubstanceProtein>

public class SubstanceProtein(
    id: SubstanceProteinId = SubstanceProteinId(),
    public val type: CodeableConcept,
    public val chains: Int,
    public val sequenceTypes: ImmutableList<CodeableConcept> = immutableListOf(),
    public val modifications: ImmutableList<CodeableConcept> = immutableListOf(),
    public val disulfideLinks: ImmutableList<String> = immutableListOf(),
) : AggregateRoot<SubstanceProtein>(id) {
    init {
        require(chains > 0)
    }
}
