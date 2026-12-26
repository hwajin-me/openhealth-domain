package us.myong.openhealth.domain.model

import java.math.BigDecimal

public typealias AIInsightReportId = Id<AIInsightReport>

public data class AIInsightReviewed(
    override val aggregateId: AIInsightReportId,
    public val decision: ClinicalReviewDecision,
    public val correction: Identifier?,
) : DomainEvent<AIInsightReport> {
    init {
        require(correction == null || decision.status == ReviewStatus.ACCEPTED)
    }
}

/** Acceptance is a review decision. It never creates a diagnosis or a medication order. */
public class AIInsightReport(
    id: AIInsightReportId = AIInsightReportId(),
    artifact: AIAnalysisArtifact,
) : AggregateRoot<AIInsightReport>(id) {
    public val artifactId: AIAnalysisArtifactId = artifact.id
    public val patientId: PatientId = artifact.patientId
    public val original: Identifier = artifact.content
    public val evidence: ImmutableList<AnalysisEvidence> = artifact.evidence
    private val generatedAt = artifact.createdAt

    public var reviews: ImmutableList<AIInsightReviewed> = immutableListOf()
        private set

    public val status: ReviewStatus get() = reviews.lastOrNull()?.decision?.status ?: ReviewStatus.PENDING

    public val approvedContent: Identifier?
        get() = if (status == ReviewStatus.ACCEPTED) reviews.last().correction ?: original else null

    /** Pin the recommendation to the exact clinical versions that generated this report. */
    public fun recommendation(
        id: AIRecommendationTraceId = AIRecommendationTraceId(),
        recommendation: CodeableConcept,
        sources: ImmutableList<AnalysisEvidence>,
        confidence: BigDecimal? = null,
        guidelines: ImmutableList<Canonical> = immutableListOf(),
    ): AIRecommendationTrace {
        require(evidence.containsAll(sources))
        return AIRecommendationTrace(id, this.id, patientId, recommendation, sources, confidence, guidelines)
    }

    public fun review(
        decision: ClinicalReviewDecision,
        correction: Identifier? = null,
    ) {
        val previous =
            reviews
                .lastOrNull()
                ?.decision
                ?.reviewer
                ?.recordedAt ?: generatedAt
        require(decision.reviewer.recordedAt >= previous)
        require(reviews.none { it.decision.reviewer.requestId == decision.reviewer.requestId })
        val event = AIInsightReviewed(id, decision, correction)
        reviews = ImmutableList(reviews + record(event))
    }
}
