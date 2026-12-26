package us.myong.openhealth.domain.model

public typealias SubstanceSourceMaterialId = Id<SubstanceSourceMaterial>

public class SubstanceSourceMaterial(
    id: SubstanceSourceMaterialId = SubstanceSourceMaterialId(),
    public val type: CodeableConcept,
    public val organism: CodeableConcept,
    public val country: CodeableConcept? = null,
    public val developmentStage: CodeableConcept? = null,
    public val parts: ImmutableList<CodeableConcept> = immutableListOf(),
    public val parentSubstances: ImmutableList<Identifier> = immutableListOf(),
) : AggregateRoot<SubstanceSourceMaterial>(id)
