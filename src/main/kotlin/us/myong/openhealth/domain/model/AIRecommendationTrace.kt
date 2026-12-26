package us.myong.openhealth.domain.model

import java.math.BigDecimal

public typealias AIRecommendationTraceId = Id<AIRecommendationTrace>

public class AIRecommendationTrace(
    id: AIRecommendationTraceId = AIRecommendationTraceId(),
    public val reportId: AIInsightReportId,
    public val patientId: PatientId,
    public val recommendation: CodeableConcept,
    public val evidence: ImmutableList<AnalysisEvidence>,
    public val confidence: BigDecimal? = null,
    public val guidelines: ImmutableList<Canonical> = immutableListOf(),
) : AggregateRoot<AIRecommendationTrace>(id) {
    init {
        require(confidence == null || confidence in BigDecimal.ZERO..BigDecimal.ONE)
        evidence.requireEvidenceFor(patientId)
    }
}
