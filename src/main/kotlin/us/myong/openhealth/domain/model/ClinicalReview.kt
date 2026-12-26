package us.myong.openhealth.domain.model

import java.math.BigDecimal

public typealias ClinicalReviewId = Id<ClinicalReview>

public enum class ReviewStatus { PENDING, ACCEPTED, REJECTED }

public data class ClinicalReviewDecision(
    public val status: ReviewStatus,
    public val reviewer: ActionContext,
    public val reason: CodeableConcept,
) {
    init {
        require(status != ReviewStatus.PENDING)
        reviewer.requireHuman()
    }
}

/** A derived candidate stays separate from the clinical record, even after a review decision. */
public class ClinicalReview(
    id: ClinicalReviewId = ClinicalReviewId(),
    public val patientId: PatientId,
    public val evidence: RecordVersion,
    public val proposed: CodeableConcept,
    public val origin: ActionContext,
    public val confidence: BigDecimal,
    public val mappingMethod: Code,
    public val importBatch: ImportBatchId? = null,
    public val consent: ConsentId? = null,
) : AggregateRoot<ClinicalReview>(id) {
    init {
        require(confidence in BigDecimal.ZERO..BigDecimal.ONE)
        evidence.requirePatient(patientId)
        if (origin.source == RecordSource.PAYMENT_STATEMENT) require(importBatch != null && consent != null)
    }

    public var decision: ClinicalReviewDecision? = null
        private set

    public val status: ReviewStatus get() = decision?.status ?: ReviewStatus.PENDING

    public fun review(result: ClinicalReviewDecision) {
        check(decision == null)
        require(result.reviewer.recordedAt >= origin.recordedAt && result.reviewer.requestId != origin.requestId)
        decision = result
    }
}
