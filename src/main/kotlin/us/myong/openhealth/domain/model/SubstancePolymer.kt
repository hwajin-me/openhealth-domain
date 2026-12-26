package us.myong.openhealth.domain.model

public typealias SubstancePolymerId = Id<SubstancePolymer>

public class SubstancePolymer(
    id: SubstancePolymerId = SubstancePolymerId(),
    public val classification: CodeableConcept,
    public val geometry: CodeableConcept? = null,
    public val monomers: ImmutableList<CodeableConcept>,
    public val modifications: ImmutableList<CodeableConcept> = immutableListOf(),
    public val repeatUnits: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<SubstancePolymer>(id) {
    init {
        require(monomers.isNotEmpty())
    }
}
