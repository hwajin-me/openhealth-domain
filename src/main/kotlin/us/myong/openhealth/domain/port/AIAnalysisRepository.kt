package us.myong.openhealth.domain.port

import us.myong.openhealth.domain.model.AIAnalysisArtifact
import us.myong.openhealth.domain.model.AIAnalysisJob
import us.myong.openhealth.domain.model.AIAnalysisRequest
import us.myong.openhealth.domain.model.AIConversation
import us.myong.openhealth.domain.model.AIInsightReport
import us.myong.openhealth.domain.model.Identifier
import us.myong.openhealth.domain.model.PatientId
import java.time.Instant

public interface AIAnalysisRepository : AggregateRepository<AIAnalysisJob> {
    /** Atomically select and transition one due job in priority, creation time and ID order. */
    public fun claimNext(at: Instant): Versioned<AIAnalysisJob>?
}

/** Read-only history, newest first with an ascending ID tie-breaker. */
public fun interface AIJobHistory {
    public fun forPatient(
        patientId: PatientId,
        request: PageRequest,
    ): PageResult<Versioned<AIAnalysisJob>>
}

public interface AIReportRepository : AggregateRepository<AIInsightReport> {
    public fun findByPatient(patientId: PatientId): List<Versioned<AIInsightReport>>

    public fun findByPatient(
        patientId: PatientId,
        request: PageRequest,
    ): PageResult<Versioned<AIInsightReport>> = findByPatient(patientId).page(request)
}

public interface AIConversationRepository : AggregateRepository<AIConversation> {
    public fun findBySession(session: Identifier): Versioned<AIConversation>?
}

/** A provider adapter resolves the approved input and stores output outside the shared domain. */
public fun interface AIAnalysisProvider {
    public fun analyze(request: AIAnalysisRequest): AIAnalysisArtifact
}
