package us.myong.openhealth.domain.model

public typealias MedicationKnowledgeId = Id<MedicationKnowledge>

public class MedicationKnowledge(
    id: MedicationKnowledgeId = MedicationKnowledgeId(),
    public val code: CodeableConcept,
    public val status: MedicationStatus? = null,
    public val form: CodeableConcept? = null,
    public val manufacturer: OrganizationId? = null,
    public val ingredients: ImmutableList<Ingredient> = immutableListOf(),
    public val synonyms: ImmutableList<String> = immutableListOf(),
    public val indications: ImmutableList<CodeableConcept> = immutableListOf(),
    public val contraindications: ImmutableList<CodeableConcept> = immutableListOf(),
    public val routes: ImmutableList<CodeableConcept> = immutableListOf(),
    public val monitoring: ImmutableList<ObservationDefinitionId> = immutableListOf(),
) : AggregateRoot<MedicationKnowledge>(id)
