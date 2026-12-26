package us.myong.openhealth.adapter.jpa

import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import us.myong.openhealth.domain.model.AIAnalysisJob
import us.myong.openhealth.domain.model.AIAnalysisJobId
import us.myong.openhealth.domain.model.AIJobStatus
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.port.AIAnalysisRepository
import us.myong.openhealth.domain.port.AIJobHistory
import us.myong.openhealth.domain.port.EventOutbox
import us.myong.openhealth.domain.port.PageRequest
import us.myong.openhealth.domain.port.PageResult
import us.myong.openhealth.domain.port.Versioned
import java.time.Instant
import java.time.temporal.ChronoUnit

public interface AIJobRows : JpaAggregateRepository<AIJobEntity> {
    @Query(
        value =
            "select j from AIJobEntity j where j.patientId = :patientId " +
                "order by j.createdAt desc, coalesce(j.createdNanos, 0) desc, j.id asc",
        countQuery = "select count(j) from AIJobEntity j where j.patientId = :patientId",
    )
    public fun history(
        @Param("patientId") patientId: String,
        pageable: Pageable,
    ): Page<AIJobEntity>

    public fun due(
        status: AIJobStatus,
        at: Instant,
        pageable: Pageable,
    ): List<AIJobEntity> = dueAtPrecision(status, at.truncatedTo(ChronoUnit.MICROS), at.nano % 1_000, pageable)

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        "select j from AIJobEntity j where j.status = :status " +
            "and (j.createdAt < :at or (j.createdAt = :at and coalesce(j.createdNanos, 0) <= :nanos)) " +
            "and (j.scheduledAt is null or j.scheduledAt < :at " +
            "or (j.scheduledAt = :at and coalesce(j.scheduledNanos, 0) <= :nanos)) " +
            "order by j.priority desc, j.createdAt asc, coalesce(j.createdNanos, 0) asc, j.id asc",
    )
    public fun dueAtPrecision(
        @Param("status") status: AIJobStatus,
        @Param("at") at: Instant,
        @Param("nanos") nanos: Int,
        pageable: Pageable,
    ): List<AIJobEntity>
}

public class JpaAIAnalysisRepository(
    private val rows: AIJobRows,
    outbox: EventOutbox<AIAnalysisJob>,
    manager: PlatformTransactionManager,
) : AIAnalysisRepository,
    AIJobHistory {
    private val store = SpringDataAggregateAdapter(rows, AIJobMapper, outbox, manager)
    private val transactions = TransactionTemplate(manager)

    override fun find(id: AIAnalysisJobId): Versioned<AIAnalysisJob>? = store.find(id)

    override fun forPatient(
        patientId: PatientId,
        request: PageRequest,
    ): PageResult<Versioned<AIAnalysisJob>> = store.findPage(request) { rows.history(patientId.value, it) }

    override fun insert(aggregate: AIAnalysisJob): Versioned<AIAnalysisJob> = store.insert(aggregate)

    override fun update(snapshot: Versioned<AIAnalysisJob>): Versioned<AIAnalysisJob> = store.update(snapshot)

    override fun claimNext(at: Instant): Versioned<AIAnalysisJob>? =
        transactions.execute {
            val row = rows.due(AIJobStatus.PENDING, at, Pageable.ofSize(1)).firstOrNull() ?: return@execute null
            val snapshot = store.restore(row)
            snapshot.aggregate.claim(at)
            store.update(snapshot)
        }
}
