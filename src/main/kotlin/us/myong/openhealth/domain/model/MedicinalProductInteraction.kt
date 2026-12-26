package us.myong.openhealth.domain.model

public typealias MedicinalProductInteractionId = Id<MedicinalProductInteraction>

public class MedicinalProductInteraction(
    id: MedicinalProductInteractionId = MedicinalProductInteractionId(),
    public val products: ImmutableList<MedicinalProductId>,
    public val interactants: ImmutableList<CodeableConcept>,
    public val type: CodeableConcept? = null,
    public val effect: CodeableConcept? = null,
    public val incidence: CodeableConcept? = null,
    public val description: String? = null,
) : AggregateRoot<MedicinalProductInteraction>(id) {
    init {
        require(products.isNotEmpty())
        require(interactants.isNotEmpty())
        require(description == null || description.isNotBlank())
    }
}
