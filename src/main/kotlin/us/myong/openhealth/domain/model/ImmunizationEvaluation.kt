package us.myong.openhealth.domain.model

public typealias ImmunizationEvaluationId = Id<ImmunizationEvaluation>

public enum class EvaluationStatus { COMPLETED, ENTERED_IN_ERROR }

public class ImmunizationEvaluation(
    id: ImmunizationEvaluationId = ImmunizationEvaluationId(),
    public val patientId: PatientId,
    public val status: EvaluationStatus,
    public val targetDisease: CodeableConcept,
    public val event: ImmunizationId,
    public val doseStatus: CodeableConcept,
    public val reasons: ImmutableList<CodeableConcept> = immutableListOf(),
    public val evaluatedAt: ClinicalTime? = null,
    public val series: String? = null,
    public val authority: OrganizationId? = null,
) : AggregateRoot<ImmunizationEvaluation>(id) {
    init {
        require(series == null || series.isNotBlank())
    }
}
