package us.myong.openhealth.domain.model

public typealias MedicinalProductPharmaceuticalId = Id<MedicinalProductPharmaceutical>

public class MedicinalProductPharmaceutical(
    id: MedicinalProductPharmaceuticalId = MedicinalProductPharmaceuticalId(),
    public val doseForm: CodeableConcept,
    public val routes: ImmutableList<CodeableConcept>,
    public val ingredients: ImmutableList<MedicinalProductIngredientId> = immutableListOf(),
    public val devices: ImmutableList<DeviceDefinitionId> = immutableListOf(),
    public val unit: CodeableConcept? = null,
) : AggregateRoot<MedicinalProductPharmaceutical>(id) {
    init {
        require(routes.isNotEmpty())
    }
}
