package us.myong.openhealth.domain.model

public typealias AllergyIntoleranceId = Id<AllergyIntolerance>

public enum class AllergyStatus { ACTIVE, INACTIVE, RESOLVED }

public enum class AllergyVerification { UNCONFIRMED, CONFIRMED, REFUTED, ENTERED_IN_ERROR }

public enum class SensitivityType { ALLERGY, INTOLERANCE }

public enum class AllergenCategory { FOOD, MEDICATION, ENVIRONMENT, BIOLOGIC }

public enum class Criticality { LOW, HIGH, UNABLE_TO_ASSESS }

public enum class ReactionSeverity { MILD, MODERATE, SEVERE }

public data class Reaction(
    public val manifestations: ImmutableList<CodeableConcept>,
    public val substance: CodeableConcept? = null,
    public val severity: ReactionSeverity? = null,
    public val onset: ClinicalTime? = null,
    public val exposureRoute: CodeableConcept? = null,
    public val description: String? = null,
) {
    init {
        require(manifestations.isNotEmpty())
        require(description == null || description.isNotBlank())
    }
}

public class AllergyIntolerance(
    id: AllergyIntoleranceId = AllergyIntoleranceId(),
    public val patientId: PatientId,
    public val code: CodeableConcept,
    public val status: AllergyStatus?,
    public val verification: AllergyVerification? = null,
    public val type: SensitivityType? = null,
    public val categories: ImmutableList<AllergenCategory> = immutableListOf(),
    public val criticality: Criticality? = null,
    public val encounterId: EncounterId? = null,
    public val onset: ClinicalTime? = null,
    public val recordedAt: ClinicalTime? = null,
    public val recorder: CareProvider? = null,
    reactions: ImmutableList<Reaction> = immutableListOf(),
) : AggregateRoot<AllergyIntolerance>(id) {
    init {
        require((status == null) == (verification == AllergyVerification.ENTERED_IN_ERROR))
    }

    public var reactions: ImmutableList<Reaction> = reactions
        private set

    public fun recordReaction(reaction: Reaction) {
        check(verification != AllergyVerification.ENTERED_IN_ERROR && verification != AllergyVerification.REFUTED)
        reactions = ImmutableList(reactions + reaction)
    }
}
