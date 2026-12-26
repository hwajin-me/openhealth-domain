package us.myong.openhealth.domain.model

public typealias PlanDefinitionId = Id<PlanDefinition>

public data class PlanAction(
    public val code: Code,
    public val definition: Canonical,
    public val title: String,
    public val triggers: ImmutableList<ClinicalTrigger> = immutableListOf(),
) {
    init {
        require(title.isNotBlank())
    }
}

public class PlanDefinition(
    id: PlanDefinitionId = PlanDefinitionId(),
    public val publication: Publication,
    public val type: CodeableConcept? = null,
    public val goals: ImmutableList<CodeableConcept> = immutableListOf(),
    public val actions: ImmutableList<PlanAction> = immutableListOf(),
    public val libraries: ImmutableList<Canonical> = immutableListOf(),
    public val period: ClinicalPeriod? = null,
) : AggregateRoot<PlanDefinition>(id) {
    init {
        require(actions.distinctBy { it.code }.size == actions.size)
    }
}
