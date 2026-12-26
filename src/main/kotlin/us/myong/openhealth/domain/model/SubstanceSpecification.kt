package us.myong.openhealth.domain.model

public typealias SubstanceSpecificationId = Id<SubstanceSpecification>

public class SubstanceSpecification(
    id: SubstanceSpecificationId = SubstanceSpecificationId(),
    public val name: String,
    public val identifier: Identifier? = null,
    public val type: CodeableConcept? = null,
    public val status: CodeableConcept? = null,
    public val codes: ImmutableList<Coding> = immutableListOf(),
    public val source: SubstanceSourceMaterialId? = null,
    public val structure: RecordLink<*>? = null,
    public val references: SubstanceReferenceInformationId? = null,
) : AggregateRoot<SubstanceSpecification>(id) {
    init {
        require(name.isNotBlank())
    }
}
