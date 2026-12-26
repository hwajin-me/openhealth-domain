package us.myong.openhealth.domain.model

public typealias SpecimenDefinitionId = Id<SpecimenDefinition>

public data class SpecimenContainer(
    public val type: CodeableConcept,
    public val minimumVolume: Quantity? = null,
    public val additive: CodeableConcept? = null,
    public val temperature: QuantityRange? = null,
) {
    init {
        minimumVolume?.requirePositiveAmount()
    }
}

public class SpecimenDefinition(
    id: SpecimenDefinitionId = SpecimenDefinitionId(),
    public val type: CodeableConcept,
    public val preparation: ImmutableList<CodeableConcept> = immutableListOf(),
    public val collection: ImmutableList<CodeableConcept> = immutableListOf(),
    public val containers: ImmutableList<SpecimenContainer> = immutableListOf(),
) : AggregateRoot<SpecimenDefinition>(id)
