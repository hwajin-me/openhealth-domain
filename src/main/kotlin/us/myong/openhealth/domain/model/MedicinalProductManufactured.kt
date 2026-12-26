package us.myong.openhealth.domain.model

public typealias MedicinalProductManufacturedId = Id<MedicinalProductManufactured>

public class MedicinalProductManufactured(
    id: MedicinalProductManufacturedId = MedicinalProductManufacturedId(),
    public val doseForm: CodeableConcept,
    public val quantity: Quantity,
    public val ingredients: ImmutableList<MedicinalProductIngredientId> = immutableListOf(),
    public val manufacturers: ImmutableList<OrganizationId> = immutableListOf(),
    public val unit: CodeableConcept? = null,
) : AggregateRoot<MedicinalProductManufactured>(id) {
    init {
        quantity.requirePositiveAmount()
    }
}
