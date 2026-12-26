package us.myong.openhealth.domain.model

public typealias MedicinalProductIngredientId = Id<MedicinalProductIngredient>

public class MedicinalProductIngredient(
    id: MedicinalProductIngredientId = MedicinalProductIngredientId(),
    public val role: CodeableConcept,
    public val substance: SubstanceSpecificationId,
    public val strength: Ratio? = null,
    public val allergenic: Boolean? = null,
    public val manufacturers: ImmutableList<OrganizationId> = immutableListOf(),
) : AggregateRoot<MedicinalProductIngredient>(id) {
    init {
        strength?.numerator?.requirePositiveAmount()
        strength?.denominator?.requirePositiveAmount()
    }
}
