package us.myong.openhealth.domain.model

public typealias ActivityDefinitionId = Id<ActivityDefinition>

public class ActivityDefinition(
    id: ActivityDefinitionId = ActivityDefinitionId(),
    public val publication: Publication,
    public val kind: Code,
    public val code: CodeableConcept? = null,
    public val intent: RequestIntent? = null,
    public val priority: RequestPriority? = null,
    public val timing: Schedule? = null,
    public val product: MedicationChoice? = null,
    public val dosage: ImmutableList<Dosage> = immutableListOf(),
    public val libraries: ImmutableList<Canonical> = immutableListOf(),
) : AggregateRoot<ActivityDefinition>(id) {
    public val requestKind: RequestResourceType = kind.requireBinding(RequestResourceType.entries)
}
