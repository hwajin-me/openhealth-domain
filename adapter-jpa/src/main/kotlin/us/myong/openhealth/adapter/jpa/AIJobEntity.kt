package us.myong.openhealth.adapter.jpa

import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Index
import jakarta.persistence.Table
import us.myong.openhealth.domain.model.AIAnalysisArtifactId
import us.myong.openhealth.domain.model.AIAnalysisJob
import us.myong.openhealth.domain.model.AIAnalysisJobId
import us.myong.openhealth.domain.model.AIExecution
import us.myong.openhealth.domain.model.AIInputReference
import us.myong.openhealth.domain.model.AIJobStatus
import us.myong.openhealth.domain.model.AIJobStatusChanged
import us.myong.openhealth.domain.model.AIModel
import us.myong.openhealth.domain.model.AIProgress
import us.myong.openhealth.domain.model.AIPromptId
import us.myong.openhealth.domain.model.AIPromptRevision
import us.myong.openhealth.domain.model.Code
import us.myong.openhealth.domain.model.DomainEvent
import us.myong.openhealth.domain.model.Namespace
import us.myong.openhealth.domain.model.PatientId
import java.time.Instant
import java.time.temporal.ChronoUnit

@Entity
@Table(
    name = "oh_ai_job",
    indexes = [
        Index(name = "oh_ai_job_due", columnList = "status,priority,createdAt"),
        Index(name = "oh_ai_job_history", columnList = "patientId,createdAt,createdNanos,id"),
    ],
)
public open class AIJobEntity internal constructor(
    id: String,
) : AggregateEntity(id) {
    protected constructor() : this("")

    internal lateinit var patientId: String
    internal lateinit var analysisType: String
    internal lateinit var provider: String
    internal lateinit var modelName: String
    internal var modelVersion: String? = null
    internal lateinit var inputSource: String
    internal lateinit var inputKey: String
    internal var promptId: String? = null
    internal var promptRevision: Long? = null
    internal lateinit var createdAt: Instant
    internal var priority: Int = 5

    @field:Enumerated(EnumType.STRING)
    internal lateinit var status: AIJobStatus
    internal var scheduledAt: Instant? = null
    internal var startedAt: Instant? = null
    internal var completedAt: Instant? = null
    internal var resultId: String? = null
    internal var failureCode: String? = null
    internal var retryCount: Int = 0
    internal var cancellationReason: String? = null
    internal var phase: String? = null
    internal var progressCompleted: Int? = null
    internal var progressTotal: Int? = null
    internal var progressAt: Instant? = null

    // timestamp(6) stores whole microseconds. Null remainders preserve existing rows.
    internal var createdNanos: Int? = null
    internal var scheduledNanos: Int? = null
    internal var startedNanos: Int? = null
    internal var completedNanos: Int? = null
    internal var progressNanos: Int? = null
}

public object AIJobMapper : AggregateMapper<AIAnalysisJob, AIJobEntity> {
    override fun create(aggregate: AIAnalysisJob): AIJobEntity =
        AIJobEntity(aggregate.id.value).also { update(aggregate, it) }

    override fun update(
        aggregate: AIAnalysisJob,
        entity: AIJobEntity,
    ): Unit = update(aggregate, entity, aggregate.pendingEvents)

    override fun update(
        aggregate: AIAnalysisJob,
        entity: AIJobEntity,
        changes: List<DomainEvent<AIAnalysisJob>>,
    ) {
        require(aggregate.id.value == entity.id)
        if (entity.version != null) {
            require(aggregate.patientId.value == entity.patientId) { "A job cannot change patient" }
            require(aggregate.analysisType.value == entity.analysisType)
            require(aggregate.input.source.value == entity.inputSource && aggregate.input.key.value == entity.inputKey)
            require(aggregate.model == AIModel(Code(entity.provider), entity.modelName, entity.modelVersion))
            require(aggregate.prompt?.promptId?.value == entity.promptId)
            require(aggregate.prompt?.version == entity.promptRevision)
            require(aggregate.priority == entity.priority)
            require(aggregate.createdAt == entity.createdAt.withRemainder(entity.createdNanos))
            val origin =
                if (changes.isEmpty()) {
                    aggregate.execution
                } else {
                    requireNotNull((changes.first() as? AIJobStatusChanged)?.previous)
                }
            require(origin == restore(entity).execution) {
                "The transition must start from the persisted execution"
            }
            if (changes.isEmpty()) return
        } else {
            entity.patientId = aggregate.patientId.value
            entity.analysisType = aggregate.analysisType.value
            entity.provider = aggregate.model.provider.value
            entity.modelName = aggregate.model.name
            entity.modelVersion = aggregate.model.version
            entity.inputSource = aggregate.input.source.value
            entity.inputKey = aggregate.input.key.value
            entity.promptId = aggregate.prompt?.promptId?.value
            entity.promptRevision = aggregate.prompt?.version
            entity.createdAt = aggregate.createdAt.truncatedTo(ChronoUnit.MICROS)
            entity.createdNanos = aggregate.createdAt.remainder()
            entity.priority = aggregate.priority
        }
        with(aggregate.execution) {
            entity.status = status
            entity.scheduledAt = scheduledAt?.truncatedTo(ChronoUnit.MICROS)
            entity.scheduledNanos = scheduledAt?.remainder()
            entity.startedAt = startedAt?.truncatedTo(ChronoUnit.MICROS)
            entity.startedNanos = startedAt?.remainder()
            entity.completedAt = completedAt?.truncatedTo(ChronoUnit.MICROS)
            entity.completedNanos = completedAt?.remainder()
            entity.resultId = resultId?.value
            entity.failureCode = error?.value
            entity.retryCount = retryCount
            entity.cancellationReason = cancellationReason?.value
            entity.phase = progress?.phase?.value
            entity.progressCompleted = progress?.completed
            entity.progressTotal = progress?.total
            entity.progressAt = progress?.recordedAt?.truncatedTo(ChronoUnit.MICROS)
            entity.progressNanos = progress?.recordedAt?.remainder()
        }
    }

    private fun Instant.remainder(): Int? = (nano % 1_000).takeIf { it != 0 }

    private fun Instant?.withRemainder(nanos: Int?): Instant? {
        if (nanos == null) return this
        check(this != null && nano % 1_000 == 0 && nanos in 0..999) { "Invalid timestamp remainder" }
        return plusNanos(nanos.toLong())
    }

    override fun restore(entity: AIJobEntity): AIAnalysisJob =
        with(entity) {
            check((promptId == null) == (promptRevision == null))
            check((phase == null) == (progressAt == null))
            check(progressAt != null || progressNanos == null)
            check((phase == null) == (progressCompleted == null))
            check((phase == null) == (progressTotal == null))
            val patient = PatientId(patientId)
            AIAnalysisJob(
                AIAnalysisJobId(id),
                patient,
                Code(analysisType),
                AIModel(Code(provider), modelName, modelVersion),
                AIInputReference(patient, Namespace(inputSource), Code(inputKey)),
                checkNotNull(createdAt.withRemainder(createdNanos)),
                priority,
                promptId?.let { AIPromptRevision(AIPromptId(it), checkNotNull(promptRevision)) },
                AIExecution(
                    status,
                    scheduledAt.withRemainder(scheduledNanos),
                    startedAt.withRemainder(startedNanos),
                    completedAt.withRemainder(completedNanos),
                    resultId?.let { AIAnalysisArtifactId(it) },
                    failureCode?.let { Code(it) },
                    retryCount,
                    phase?.let {
                        AIProgress(
                            Code(it),
                            checkNotNull(progressCompleted),
                            checkNotNull(progressTotal),
                            checkNotNull(progressAt.withRemainder(progressNanos)),
                        )
                    },
                    cancellationReason?.let { Code(it) },
                ),
            )
        }
}
