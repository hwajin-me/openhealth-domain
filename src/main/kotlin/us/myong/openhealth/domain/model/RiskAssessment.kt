package us.myong.openhealth.domain.model

import java.math.BigDecimal

public typealias RiskAssessmentId = Id<RiskAssessment>

public data class Prediction(
    public val outcome: CodeableConcept,
    public val probability: BigDecimal? = null,
    public val qualitativeRisk: CodeableConcept? = null,
    public val period: ClinicalPeriod? = null,
) {
    init {
        require(probability != null || qualitativeRisk != null)
        require(probability == null || probability in BigDecimal.ZERO..BigDecimal.ONE)
    }
}

public class RiskAssessment(
    id: RiskAssessmentId = RiskAssessmentId(),
    public val patientId: PatientId,
    public val status: ObservationStatus,
    public val method: CodeableConcept? = null,
    public val effective: ClinicalTiming? = null,
    public val basis: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val predictions: ImmutableList<Prediction> = immutableListOf(),
    public val mitigation: String? = null,
    public val encounterId: EncounterId? = null,
) : AggregateRoot<RiskAssessment>(id) {
    init {
        require(mitigation == null || mitigation.isNotBlank())
    }
}
