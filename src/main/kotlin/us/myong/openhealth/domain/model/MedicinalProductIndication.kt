package us.myong.openhealth.domain.model

public typealias MedicinalProductIndicationId = Id<MedicinalProductIndication>

public class MedicinalProductIndication(
    id: MedicinalProductIndicationId = MedicinalProductIndicationId(),
    public val products: ImmutableList<MedicinalProductId>,
    public val disease: CodeableConcept,
    public val status: CodeableConcept? = null,
    public val intendedEffect: CodeableConcept? = null,
    public val population: ImmutableList<CodeableConcept> = immutableListOf(),
    public val description: String? = null,
) : AggregateRoot<MedicinalProductIndication>(id) {
    init {
        require(products.isNotEmpty())
        require(description == null || description.isNotBlank())
    }
}
