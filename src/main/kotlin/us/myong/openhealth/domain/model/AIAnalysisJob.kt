package us.myong.openhealth.domain.model

import java.time.Instant

public typealias AIAnalysisJobId = Id<AIAnalysisJob>

public data class AIInputReference(
    public val patientId: PatientId,
    public val source: Namespace,
    public val key: Code,
)

public data class AIModel(
    public val provider: Code,
    public val name: String,
    public val version: String? = null,
) {
    init {
        require(name.isNotBlank() && (version == null || version.isNotBlank()))
    }
}

public enum class AIJobStatus { PENDING, PROCESSING, COMPLETED, FAILED, CANCELLED }

/** Shared registry for the existing queue, worker selection and reporting. Other codes remain representable. */
public enum class AnalysisKind(
    public val code: Code,
) {
    IMAGING(Code("imaging")),
    VITALS(Code("vitals")),
    EXERCISE(Code("exercise")),
    LAB(Code("lab")),
    COMPREHENSIVE(Code("comprehensive")),
    DIET_PLAN(Code("dietPlan")),
    SUPPLEMENT_PLAN(Code("supplementPlan")),
    MEDICATION(Code("medication")),
    CHECKUP_PLAN(Code("checkupPlan")),
    MESH_GENERATION(Code("meshGeneration")),
    SEGMENTATION(Code("segmentation")),
    MUSCLE_SEGMENTATION(Code("muscleSegmentation")),
    LUNG_ANALYSIS(Code("lungAnalysis")),
    LIVER_ANALYSIS(Code("liverAnalysis")),
    ;

    public companion object {
        private val byCode = entries.associateBy { it.code }

        public fun from(code: Code): AnalysisKind? = byCode[code]
    }
}

/** Job IDs are stable across retries. The first claimed attempt has index zero. */
public data class AIAnalysisAttempt(
    public val jobId: AIAnalysisJobId,
    public val index: Int = 0,
) {
    init {
        require(index >= 0)
    }
}

public data class AIProgress(
    public val phase: Code,
    public val completed: Int,
    public val total: Int,
    public val recordedAt: Instant,
) {
    init {
        require(total > 0 && completed in 0..total)
    }
}

/** Validation is shared by new jobs, lifecycle transitions and rehydration. */
public data class AIExecution(
    public val status: AIJobStatus = AIJobStatus.PENDING,
    public val scheduledAt: Instant? = null,
    public val startedAt: Instant? = null,
    public val completedAt: Instant? = null,
    public val resultId: AIAnalysisArtifactId? = null,
    public val error: Code? = null,
    public val retryCount: Int = 0,
    public val progress: AIProgress? = null,
    public val cancellationReason: Code? = null,
) {
    init {
        require(retryCount >= 0)
        if (status == AIJobStatus.FAILED) require(retryCount > 0)
        if (status != AIJobStatus.CANCELLED) require((startedAt == null) == (status == AIJobStatus.PENDING))
        require((completedAt == null) == (status == AIJobStatus.PENDING || status == AIJobStatus.PROCESSING))
        require((cancellationReason != null) == (status == AIJobStatus.CANCELLED))
        require((resultId != null) == (status == AIJobStatus.COMPLETED))
        require((error != null) == (status == AIJobStatus.FAILED))
        require(startedAt == null || scheduledAt == null || startedAt >= scheduledAt)
        require(completedAt == null || startedAt == null || completedAt >= startedAt)
        require(progress == null || (startedAt != null && progress.recordedAt >= startedAt))
        require(progress == null || completedAt == null || completedAt >= progress.recordedAt)
    }
}

public data class AIJobStatusChanged(
    override val aggregateId: AIAnalysisJobId,
    public val patientId: PatientId,
    public val execution: AIExecution,
    public val occurredAt: Instant,
    public val previous: AIExecution? = null,
) : DomainEvent<AIAnalysisJob>

/** A provider receives the input and attempt identity without control over the job lifecycle. */
public class AIAnalysisRequest internal constructor(
    public val jobId: AIAnalysisJobId,
    public val analysisType: Code,
    public val input: AIInputReference,
    public val model: AIModel,
    public val prompt: AIPromptRevision?,
    public val startedAt: Instant,
    public val retryCount: Int,
) {
    public val attempt: AIAnalysisAttempt = AIAnalysisAttempt(jobId, retryCount)

    public fun result(
        id: AIAnalysisArtifactId = AIAnalysisArtifactId(),
        createdAt: Instant,
        content: Identifier,
        evidence: ImmutableList<AnalysisEvidence>,
        imagingOutput: ImagingOutput? = null,
    ): AIAnalysisArtifact {
        require(createdAt >= startedAt)
        return AIAnalysisArtifact(
            id,
            input.patientId,
            jobId,
            model,
            createdAt,
            content,
            evidence,
            attempt,
            imagingOutput,
        )
    }
}

public class AIAnalysisJob(
    id: AIAnalysisJobId = AIAnalysisJobId(),
    public val patientId: PatientId,
    public val analysisType: Code,
    public val model: AIModel,
    public val input: AIInputReference,
    public val createdAt: Instant,
    public val priority: Int = 5,
    public val prompt: AIPromptRevision? = null,
    execution: AIExecution = AIExecution(),
) : AggregateRoot<AIAnalysisJob>(id) {
    init {
        require(input.patientId == patientId)
        require(execution.startedAt == null || execution.startedAt >= createdAt)
        require(execution.completedAt == null || execution.completedAt >= createdAt)
    }

    public var execution: AIExecution = execution
        private set

    public val kind: AnalysisKind? get() = AnalysisKind.from(analysisType)

    public fun eligible(at: Instant): Boolean =
        execution.status == AIJobStatus.PENDING && createdAt <= at && execution.scheduledAt?.isAfter(at) != true

    public fun claim(at: Instant) {
        check(eligible(at))
        transition(execution.copy(status = AIJobStatus.PROCESSING, startedAt = at), at)
    }

    public fun request(): AIAnalysisRequest {
        check(execution.status == AIJobStatus.PROCESSING)
        return AIAnalysisRequest(
            id,
            analysisType,
            input,
            model,
            prompt,
            checkNotNull(execution.startedAt),
            execution.retryCount,
        )
    }

    public fun fail(
        error: Code,
        at: Instant,
    ): Unit = fail(AIAnalysisAttempt(id), error, at)

    private fun requireRunning(attempt: AIAnalysisAttempt) {
        check(execution.status == AIJobStatus.PROCESSING)
        require(attempt == AIAnalysisAttempt(id, execution.retryCount)) { "Stale analysis attempt" }
    }

    public fun reportProgress(
        attempt: AIAnalysisAttempt,
        progress: AIProgress,
    ) {
        requireRunning(attempt)
        execution.progress?.let { previous ->
            require(progress.recordedAt >= previous.recordedAt)
            if (progress.phase == previous.phase) {
                require(progress.total == previous.total && progress.completed >= previous.completed)
            }
        }
        if (progress != execution.progress) transition(execution.copy(progress = progress), progress.recordedAt)
    }

    public fun cancel(
        reason: Code,
        at: Instant,
    ) {
        check(execution.status == AIJobStatus.PENDING || execution.status == AIJobStatus.PROCESSING)
        require(at >= createdAt)
        transition(
            execution.copy(status = AIJobStatus.CANCELLED, completedAt = at, cancellationReason = reason),
            at,
        )
    }

    public fun fail(
        attempt: AIAnalysisAttempt,
        error: Code,
        at: Instant,
    ) {
        requireRunning(attempt)
        transition(
            execution.copy(
                status = AIJobStatus.FAILED,
                completedAt = at,
                error = error,
                retryCount = Math.incrementExact(execution.retryCount),
            ),
            at,
        )
    }

    public fun retry(
        at: Instant,
        scheduledAt: Instant = at,
    ) {
        check(execution.status == AIJobStatus.FAILED)
        require(at >= checkNotNull(execution.completedAt) && scheduledAt >= at)
        transition(AIExecution(scheduledAt = scheduledAt, retryCount = execution.retryCount), at)
    }

    public fun complete(
        artifact: AIAnalysisArtifact,
        at: Instant,
    ) {
        requireRunning(artifact.attempt)
        require(artifact.patientId == patientId && artifact.model == model)
        require(artifact.createdAt in checkNotNull(execution.startedAt)..at)
        when (kind) {
            AnalysisKind.IMAGING,
            AnalysisKind.MESH_GENERATION,
            AnalysisKind.SEGMENTATION,
            AnalysisKind.MUSCLE_SEGMENTATION,
            AnalysisKind.LUNG_ANALYSIS,
            AnalysisKind.LIVER_ANALYSIS,
            -> require(artifact.evidence.any { it.source.record.type in setOf(ImagingStudy::class, Media::class) })
            else -> Unit
        }
        when (artifact.imagingOutput) {
            is ImagingOutput.Mesh -> require(kind == AnalysisKind.MESH_GENERATION)
            is ImagingOutput.Segmentation ->
                require(
                    kind == AnalysisKind.SEGMENTATION ||
                        kind == AnalysisKind.MUSCLE_SEGMENTATION ||
                        kind == AnalysisKind.LUNG_ANALYSIS ||
                        kind == AnalysisKind.LIVER_ANALYSIS,
                )
            null -> Unit
        }
        transition(execution.copy(status = AIJobStatus.COMPLETED, completedAt = at, resultId = artifact.id), at)
    }

    private fun transition(
        next: AIExecution,
        at: Instant,
    ) {
        val previous = execution
        execution = next
        record(AIJobStatusChanged(id, patientId, next, at, previous))
    }
}
