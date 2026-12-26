package us.myong.openhealth.domain.model

public typealias NutritionOrderId = Id<NutritionOrder>

public class NutritionOrder(
    id: NutritionOrderId = NutritionOrderId(),
    public val patientId: PatientId,
    public val status: RequestStatus,
    public val intent: RequestIntent,
    public val orderedAt: ClinicalTime,
    public val orderer: CareProvider? = null,
    public val diets: ImmutableList<CodeableConcept> = immutableListOf(),
    public val supplements: ImmutableList<CodeableConcept> = immutableListOf(),
    public val enteralFormula: CodeableConcept? = null,
    public val allergies: ImmutableList<AllergyIntoleranceId> = immutableListOf(),
    public val excluded: ImmutableList<CodeableConcept> = immutableListOf(),
    public val instructions: String? = null,
) : AggregateRoot<NutritionOrder>(id) {
    init {
        require(instructions == null || instructions.isNotBlank())
        require(diets.isNotEmpty() || supplements.isNotEmpty() || enteralFormula != null)
    }
}
