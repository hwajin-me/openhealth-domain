package us.myong.openhealth.domain.model

public typealias CompartmentDefinitionId = Id<CompartmentDefinition>

public class CompartmentDefinition(
    id: CompartmentDefinitionId = CompartmentDefinitionId(),
    public val publication: Publication,
    public val code: Code,
    public val search: Boolean,
    public val resources: ImmutableList<Code> = immutableListOf(),
) : AggregateRoot<CompartmentDefinition>(id) {
    public val compartment: CompartmentType = code.requireBinding(CompartmentType.entries)
    public val resourceTypes: ImmutableList<R4ResourceType> = resources.resourceTypes()
}
