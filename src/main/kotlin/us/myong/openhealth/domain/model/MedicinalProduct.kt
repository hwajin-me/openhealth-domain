package us.myong.openhealth.domain.model

public typealias MedicinalProductId = Id<MedicinalProduct>

public class MedicinalProduct(
    id: MedicinalProductId = MedicinalProductId(),
    public val names: ImmutableList<String>,
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    public val type: CodeableConcept? = null,
    public val domain: CodeableConcept? = null,
    public val pharmaceutical: ImmutableList<MedicinalProductPharmaceuticalId> = immutableListOf(),
    public val packaged: ImmutableList<MedicinalProductPackagedId> = immutableListOf(),
    public val additionalMonitoring: Boolean? = null,
) : AggregateRoot<MedicinalProduct>(id) {
    init {
        require(names.isNotEmpty())
        require(names.none(String::isBlank))
    }
}
