package us.myong.openhealth.domain.model

public typealias MedicinalProductContraindicationId = Id<MedicinalProductContraindication>

public class MedicinalProductContraindication(
    id: MedicinalProductContraindicationId = MedicinalProductContraindicationId(),
    public val products: ImmutableList<MedicinalProductId>,
    public val disease: CodeableConcept,
    public val comorbidities: ImmutableList<CodeableConcept> = immutableListOf(),
    public val population: ImmutableList<CodeableConcept> = immutableListOf(),
    public val description: String? = null,
) : AggregateRoot<MedicinalProductContraindication>(id) {
    init {
        require(products.isNotEmpty())
        require(description == null || description.isNotBlank())
    }
}
