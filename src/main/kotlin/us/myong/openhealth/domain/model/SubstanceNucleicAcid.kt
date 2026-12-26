package us.myong.openhealth.domain.model

public typealias SubstanceNucleicAcidId = Id<SubstanceNucleicAcid>

public class SubstanceNucleicAcid(
    id: SubstanceNucleicAcidId = SubstanceNucleicAcidId(),
    public val sequenceType: CodeableConcept,
    public val subunitCount: Int,
    public val area: CodeableConcept? = null,
    public val modifications: ImmutableList<CodeableConcept> = immutableListOf(),
    public val sources: ImmutableList<Identifier> = immutableListOf(),
) : AggregateRoot<SubstanceNucleicAcid>(id) {
    init {
        require(subunitCount > 0)
    }
}
