package us.myong.openhealth.domain.model

public typealias MedicationId = Id<Medication>

public enum class MedicationStatus { ACTIVE, INACTIVE, ENTERED_IN_ERROR }

public sealed interface MedicationChoice {
    public data class Coded(
        public val concept: CodeableConcept,
    ) : MedicationChoice

    public data class Product(
        public val id: MedicationId,
    ) : MedicationChoice
}

public data class Ingredient(
    public val substance: CodeableConcept,
    public val active: Boolean? = null,
    public val strength: Ratio? = null,
) {
    init {
        strength?.numerator?.requirePositiveAmount()
        strength?.denominator?.requirePositiveAmount()
    }
}

public data class Batch(
    public val lotNumber: String? = null,
    public val expiration: ClinicalDate? = null,
) {
    init {
        require(lotNumber == null || lotNumber.isNotBlank())
        require(lotNumber != null || expiration != null)
    }
}

public class Medication(
    id: MedicationId = MedicationId(),
    public val code: CodeableConcept,
    public val status: MedicationStatus? = null,
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    public val form: CodeableConcept? = null,
    public val manufacturer: OrganizationId? = null,
    public val ingredients: ImmutableList<Ingredient> = immutableListOf(),
    public val batch: Batch? = null,
) : AggregateRoot<Medication>(id)
