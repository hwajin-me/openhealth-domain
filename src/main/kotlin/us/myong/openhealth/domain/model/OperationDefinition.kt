package us.myong.openhealth.domain.model

public typealias OperationDefinitionId = Id<OperationDefinition>

public enum class OperationKind { OPERATION, QUERY }

public data class OperationArgument(
    public val name: Code,
    public val input: Boolean,
    public val type: Code,
) {
    public val use: OperationParameterUse = if (input) OperationParameterUse.IN else OperationParameterUse.OUT
    public val parameterType: R4Type = requireNotNull(R4Type.from(type))
}

public class OperationDefinition(
    id: OperationDefinitionId = OperationDefinitionId(),
    public val publication: Publication,
    public val kind: OperationKind,
    public val code: Code,
    public val system: Boolean,
    public val type: Boolean,
    public val instance: Boolean,
    public val resources: ImmutableList<Code> = immutableListOf(),
    public val parameters: ImmutableList<OperationArgument> = immutableListOf(),
) : AggregateRoot<OperationDefinition>(id) {
    public val resourceTypes: ImmutableList<R4ResourceType> = resources.resourceTypes()

    init {
        require(system || type || instance)
    }
}
