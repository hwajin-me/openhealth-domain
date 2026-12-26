package us.myong.openhealth.domain.model

public typealias MedicinalProductUndesirableEffectId = Id<MedicinalProductUndesirableEffect>

public class MedicinalProductUndesirableEffect(
    id: MedicinalProductUndesirableEffectId = MedicinalProductUndesirableEffectId(),
    public val products: ImmutableList<MedicinalProductId>,
    public val symptom: CodeableConcept,
    public val severity: CodeableConcept? = null,
    public val frequency: CodeableConcept? = null,
    public val population: ImmutableList<CodeableConcept> = immutableListOf(),
    public val description: String? = null,
) : AggregateRoot<MedicinalProductUndesirableEffect>(id) {
    init {
        require(products.isNotEmpty())
        require(description == null || description.isNotBlank())
    }
}
