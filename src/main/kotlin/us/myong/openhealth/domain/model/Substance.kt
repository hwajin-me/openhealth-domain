package us.myong.openhealth.domain.model

public typealias SubstanceId = Id<Substance>

public enum class SubstanceStatus { ACTIVE, INACTIVE, ENTERED_IN_ERROR }

public class Substance(
    id: SubstanceId = SubstanceId(),
    public val code: CodeableConcept,
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    public val status: SubstanceStatus? = null,
    public val categories: ImmutableList<CodeableConcept> = immutableListOf(),
    public val ingredients: ImmutableList<Ingredient> = immutableListOf(),
    public val description: String? = null,
) : AggregateRoot<Substance>(id) {
    init {
        require(description == null || description.isNotBlank())
    }
}
