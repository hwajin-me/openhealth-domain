package us.myong.openhealth.domain.model

public typealias ChargeItemDefinitionId = Id<ChargeItemDefinition>

public class ChargeItemDefinition(
    id: ChargeItemDefinitionId = ChargeItemDefinitionId(),
    public val publication: Publication,
    public val code: CodeableConcept,
    public val price: Money,
    public val effectivePeriod: ClinicalPeriod? = null,
    public val applicability: ImmutableList<CodeableConcept> = immutableListOf(),
    public val replaces: ImmutableList<Canonical> = immutableListOf(),
) : AggregateRoot<ChargeItemDefinition>(id) {
    init {
        require(publication.canonical !in replaces)
    }
}
