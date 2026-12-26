package us.myong.openhealth.adapter.jpa

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.data.domain.PageImpl
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.orm.jpa.JpaTransactionManager
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean
import org.springframework.orm.jpa.SharedEntityManagerCreator
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter
import org.springframework.transaction.support.TransactionTemplate
import us.myong.openhealth.domain.model.AIAnalysisArtifact
import us.myong.openhealth.domain.model.AIAnalysisArtifactId
import us.myong.openhealth.domain.model.AIAnalysisJob
import us.myong.openhealth.domain.model.AIAnalysisJobId
import us.myong.openhealth.domain.model.AIExecution
import us.myong.openhealth.domain.model.AIInputReference
import us.myong.openhealth.domain.model.AIJobStatus
import us.myong.openhealth.domain.model.AIModel
import us.myong.openhealth.domain.model.AIProgress
import us.myong.openhealth.domain.model.AIPromptId
import us.myong.openhealth.domain.model.AIPromptRevision
import us.myong.openhealth.domain.model.AnalysisEvidence
import us.myong.openhealth.domain.model.Code
import us.myong.openhealth.domain.model.Identifier
import us.myong.openhealth.domain.model.Namespace
import us.myong.openhealth.domain.model.Patient
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.RecordVersion
import us.myong.openhealth.domain.model.immutableListOf
import us.myong.openhealth.domain.model.reference
import us.myong.openhealth.domain.port.EventOutbox
import us.myong.openhealth.domain.port.PageRequest
import us.myong.openhealth.domain.port.Versioned
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class JpaAIAnalysisRepositoryTest :
    FunSpec({
        val at = Instant.parse("2025-05-01T11:00:00Z")
        val patient = PatientId("synthetic")
        val model = AIModel(Code("local"), "example", "v1")

        fun job(
            id: String,
            priority: Int = 5,
            created: Instant = at,
            scheduled: Instant? = null,
            subject: PatientId = patient,
        ) = AIAnalysisJob(
            AIAnalysisJobId(id),
            subject,
            Code("summary"),
            model,
            AIInputReference(subject, Namespace("urn:example:input"), Code("i")),
            created,
            priority,
            AIPromptRevision(AIPromptId("p"), 2),
            AIExecution(scheduledAt = scheduled),
        )

        val datasource = DriverManagerDataSource("jdbc:h2:mem:ai;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000", "sa", "")
        val factory = LocalContainerEntityManagerFactoryBean()
        val jdbc = JdbcTemplate(datasource)
        lateinit var transactions: TransactionTemplate
        lateinit var atomic: SpringAggregateTransaction
        lateinit var repository: JpaAIAnalysisRepository
        lateinit var rows: AIJobRows
        lateinit var store: SpringDataAggregateAdapter<AIAnalysisJob, AIJobEntity>

        beforeSpec {
            factory.dataSource = datasource
            factory.jpaVendorAdapter = HibernateJpaVendorAdapter()
            factory.setPackagesToScan("us.myong.openhealth.adapter.jpa")
            factory.setJpaPropertyMap(mapOf("hibernate.hbm2ddl.auto" to "create-drop"))
            factory.afterPropertiesSet()
            val emf = checkNotNull(factory.getObject())
            val manager = JpaTransactionManager(emf)
            transactions = TransactionTemplate(manager)
            atomic = SpringAggregateTransaction(manager)
            rows =
                JpaRepositoryFactory(SharedEntityManagerCreator.createSharedEntityManager(emf))
                    .getRepository(AIJobRows::class.java)
            jdbc.execute("create table event_outbox (job_id varchar, revision bigint, event_count integer)")
            val outbox =
                EventOutbox<AIAnalysisJob> { id, version, events ->
                    jdbc.update("insert into event_outbox values (?, ?, ?)", id.value, version, events.size)
                }
            repository = JpaAIAnalysisRepository(rows, outbox, manager)
            store = SpringDataAggregateAdapter(rows, AIJobMapper, outbox, manager)
        }

        beforeEach {
            jdbc.update("delete from oh_ai_job")
            jdbc.update("delete from event_outbox")
        }

        afterSpec {
            factory.destroy()
            jdbc.execute("drop table if exists event_outbox")
        }

        fun eventCount() = jdbc.queryForObject("select count(*) from event_outbox", Int::class.java)

        test("history pages isolate patients, preserve nanoseconds and break ties by ascending ID") {
            repository.insert(job("a-older", created = at.plusNanos(1)))
            repository.insert(job("c-tie", created = at.plusNanos(2)))
            repository.insert(job("b-tie", created = at.plusNanos(2)))
            repository.insert(job("other", created = at.plusSeconds(1), subject = PatientId("other")))
            val eventCountBefore = eventCount()
            val first = repository.forPatient(patient, PageRequest(1, 2))
            first.totalItems shouldBe 3L
            first.totalPages shouldBe 2L
            first.map { it.aggregate.id.value }.items shouldBe listOf("b-tie", "c-tie")
            first.items.forEach {
                it.aggregate.pendingEvents.isEmpty() shouldBe true
                it.version shouldBe 0L
            }
            val last = repository.forPatient(patient, PageRequest(2, 2))
            last.items
                .single()
                .aggregate.id.value shouldBe "a-older"
            last.hasNext shouldBe false
            val pastEnd = repository.forPatient(patient, PageRequest(3, 2))
            pastEnd.items.isEmpty() shouldBe true
            pastEnd.totalItems shouldBe 3L
            repository.forPatient(PatientId("missing"), PageRequest(1, 2)).totalItems shouldBe 0L
            eventCount() shouldBe eventCountBefore
        }

        test("history refuses an offset too large for the JPA query API") {
            shouldThrow<IllegalArgumentException> { repository.forPatient(patient, PageRequest(Int.MAX_VALUE, 2)) }
        }

        test("a query cannot silently discard paging when content happens to match the requested size") {
            val original = job("unpaged")
            repository.insert(original)
            val unpaged = PageImpl(listOf(rows.findById(original.id.value).orElseThrow()))
            shouldThrow<IllegalStateException> { store.findPage(PageRequest(1, 1)) { unpaged } }
        }

        test("default UUID job and patient identities round-trip through the existing key columns") {
            val subject = PatientId()
            val original =
                AIAnalysisJob(
                    patientId = subject,
                    analysisType = Code("summary"),
                    model = model,
                    input = AIInputReference(subject, Namespace("urn:example:source"), Code("x")),
                    createdAt = at,
                )
            val uuid = requireNotNull(original.id.uuid)
            repository.insert(original)
            val loaded = checkNotNull(repository.find(AIAnalysisJobId(uuid))).aggregate
            loaded.id.uuid shouldBe uuid
            loaded.patientId.uuid shouldBe requireNotNull(subject.uuid)
        }

        test("assigned ID, model, prompt and schedule round-trip through a managed JPA entity") {
            val original = job("new", 8, at.minusSeconds(1), at)
            repository.find(original.id) shouldBe null
            val inserted = repository.insert(original)
            inserted.version shouldBe 0L
            val loaded = checkNotNull(repository.find(original.id))
            loaded.aggregate.id shouldBe original.id
            loaded.aggregate.model shouldBe original.model
            loaded.aggregate.prompt shouldBe original.prompt
            loaded.aggregate.input shouldBe original.input
            loaded.aggregate.priority shouldBe 8
            loaded.aggregate.execution shouldBe original.execution
            loaded.aggregate.pendingEvents.size shouldBe 0
            repository.update(loaded).version shouldBe loaded.version
            eventCount() shouldBe 0
        }

        test("the event-aware overload delegates to existing two-argument mappers") {
            val mapper =
                object : AggregateMapper<AIAnalysisJob, AIJobEntity> {
                    override fun create(aggregate: AIAnalysisJob) = AIJobMapper.create(aggregate)

                    override fun update(
                        aggregate: AIAnalysisJob,
                        entity: AIJobEntity,
                    ) = AIJobMapper.update(aggregate, entity)

                    override fun restore(entity: AIJobEntity) = AIJobMapper.restore(entity)
                }
            val original = job("compat")
            val row = mapper.create(original)
            original.claim(at)
            mapper.update(original, row, original.pendingEvents)
            mapper.restore(row).execution shouldBe original.execution
        }

        test("claim honors due time, highest priority, oldest creation and deterministic tie breaking") {
            listOf(
                job("future", 99, scheduled = at.plusSeconds(1)),
                job("later", 9),
                job("old", 9, at.minusSeconds(1)),
                job("low", 1),
                job("first", 9),
            ).forEach { repository.insert(it) }
            val claimed = List(4) { checkNotNull(repository.claimNext(at)).aggregate.id.value }
            claimed shouldBe listOf("old", "first", "later", "low")
            repository.claimNext(at) shouldBe null
            repository
                .claimNext(at.plusSeconds(1))
                ?.aggregate
                ?.id
                ?.value shouldBe "future"
            eventCount() shouldBe 5
        }

        test("a future job cannot displace a due job inside the same SQL microsecond") {
            repository.insert(job("scheduled", 99, scheduled = at.plusNanos(2)))
            repository.insert(job("future", 98, created = at.plusNanos(1)))
            repository.insert(job("ready", 1))
            repository.claimNext(at)?.aggregate?.id shouldBe AIAnalysisJobId("ready")
            repository.claimNext(at) shouldBe null
            repository.claimNext(at.plusNanos(1))?.aggregate?.id shouldBe AIAnalysisJobId("future")
            repository.claimNext(at.plusNanos(2))?.aggregate?.id shouldBe AIAnalysisJobId("scheduled")
            eventCount() shouldBe 3
        }

        test("submicrosecond creation order takes precedence over the lexical key") {
            repository.insert(job("a", created = at.plusNanos(300)))
            repository.insert(job("z", created = at.plusNanos(200)))
            repository.claimNext(at.plusSeconds(1))?.aggregate?.id shouldBe AIAnalysisJobId("z")
        }

        test("all execution timestamps survive a SQL precision boundary and exact eligibility") {
            val created = at.minusNanos(1)
            val scheduled = at.plusNanos(999)
            val key = repository.insert(job("precise", created = created, scheduled = scheduled)).aggregate.id
            val running = checkNotNull(repository.claimNext(scheduled))
            val progress = AIProgress(Code("images"), 1, 3, scheduled.plusNanos(5))
            running.aggregate.reportProgress(running.aggregate.request().attempt, progress)
            running.aggregate.cancel(Code("stop"), scheduled.plusNanos(8))
            repository.update(running)
            val restored = checkNotNull(repository.find(key)).aggregate
            restored.createdAt shouldBe created
            restored.execution shouldBe running.aggregate.execution
        }

        test("a reconstructed job cannot move its immutable creation time by one nanosecond") {
            val saved = repository.insert(job("origin"))
            val other = job("origin", created = at.plusNanos(1))
            other.claim(at.plusSeconds(1))
            shouldThrow<IllegalArgumentException> { repository.update(Versioned(other, saved.version)) }
            eventCount() shouldBe 0
        }

        test("a scheduled retry completes once and rehydrates only the output reference") {
            val id = repository.insert(job("retry")).aggregate.id
            val first = checkNotNull(repository.claimNext(at))
            first.aggregate.fail(Code("timeout"), at)
            repository.update(first)
            val failed = checkNotNull(repository.find(id))
            val later = at.plusSeconds(30)
            failed.aggregate.retry(at, later)
            repository.update(failed)
            repository.claimNext(at) shouldBe null
            val next = checkNotNull(repository.claimNext(later))
            val version = RecordVersion(Patient(patient).reference(), 1)
            val artifact =
                AIAnalysisArtifact(
                    AIAnalysisArtifactId("result"),
                    patient,
                    id,
                    model,
                    later,
                    Identifier("external"),
                    immutableListOf(AnalysisEvidence(patient, version)),
                    next.aggregate.request().attempt,
                )
            next.aggregate.complete(artifact, later)
            val saved = repository.update(next)
            val restored = checkNotNull(repository.find(id))
            restored.version shouldBe saved.version
            restored.aggregate.execution shouldBe next.aggregate.execution
            restored.aggregate.execution.resultId shouldBe artifact.id
            restored.aggregate.execution.retryCount shouldBe 1
            repository.claimNext(later) shouldBe null
            eventCount() shouldBe 5
        }

        test("an existing job cannot be reassigned to a different patient even with the current version") {
            val stored = repository.insert(job("owner"))
            val foreign = job("owner", subject = PatientId("other"))
            foreign.claim(at)
            shouldThrow<IllegalArgumentException> { repository.update(Versioned(foreign, stored.version)) }
            repository.find(foreign.id)?.aggregate?.patientId shouldBe patient
            eventCount() shouldBe 0
            foreign.pendingEvents.size shouldBe 1
        }

        test("a reconstructed job cannot reset or replay a cancelled job with the current version") {
            val initial = repository.insert(job("terminal"))
            initial.aggregate.cancel(Code("withdrawn"), at)
            val saved = repository.update(initial)
            val replacement = job("terminal")
            shouldThrow<IllegalArgumentException> { repository.update(Versioned(replacement, saved.version)) }
            replacement.cancel(Code("withdrawn"), at)
            shouldThrow<IllegalArgumentException> { repository.update(Versioned(replacement, saved.version)) }
            val restored = checkNotNull(repository.find(saved.aggregate.id))
            restored.aggregate.execution shouldBe saved.aggregate.execution
            restored.version shouldBe saved.version
            eventCount() shouldBe 1
        }

        test("priority and creation time cannot be replaced by rebuilding the same job") {
            val saved = repository.insert(job("immutable"))
            listOf(job("immutable", 9), job("immutable", created = at.minusSeconds(1))).forEach {
                shouldThrow<IllegalArgumentException> { repository.update(Versioned(it, saved.version)) }
            }
            eventCount() shouldBe 0
        }

        test("job origin checks retain nanosecond times across successive local transitions") {
            val precise = at.plusNanos(123456789)
            val initial = repository.insert(job("nanos", created = precise))
            initial.aggregate.claim(precise)
            val running = repository.update(initial)
            val progress = AIProgress(Code("download"), 1, 2, precise.plusNanos(1))
            running.aggregate.reportProgress(running.aggregate.request().attempt, progress)
            running.aggregate.fail(Code("network"), precise.plusSeconds(1))
            running.aggregate.retry(precise.plusSeconds(2))
            val pending = repository.update(running)
            val restored = checkNotNull(repository.find(initial.aggregate.id))
            restored.version shouldBe pending.version
            restored.aggregate.execution.status shouldBe AIJobStatus.PENDING
            restored.aggregate.execution.retryCount shouldBe 1
            restored.aggregate.execution shouldBe pending.aggregate.execution
            restored.aggregate.createdAt shouldBe precise
            eventCount() shouldBe 2
        }

        test("unpaired or out of range timestamp remainders cannot produce a restored job") {
            val row = AIJobMapper.create(job("remainder"))
            row.startedNanos = 1
            shouldThrow<IllegalStateException> { AIJobMapper.restore(row) }
            row.startedNanos = null
            row.progressNanos = 1
            shouldThrow<IllegalStateException> { AIJobMapper.restore(row) }
            row.progressNanos = null
            for (invalid in listOf(-1, 1000)) {
                row.createdNanos = invalid
                shouldThrow<IllegalStateException> { AIJobMapper.restore(row) }
            }
        }

        test("missing updates fail instead of accidentally inserting a new aggregate") {
            val missing = job("missing")
            shouldThrow<OptimisticLockingFailureException> { repository.update(Versioned(missing, 0)) }
            repository.find(missing.id) shouldBe null
        }

        test("stale writes cannot replace the winning state or acknowledge pending events") {
            val inserted = repository.insert(job("lock"))
            val stale = checkNotNull(repository.find(inserted.aggregate.id))
            inserted.aggregate.claim(at)
            repository.update(inserted).version shouldBe 1L
            inserted.aggregate.pendingEvents.size shouldBe 0
            stale.aggregate.claim(at.plusSeconds(1))
            shouldThrow<OptimisticLockingFailureException> { repository.update(stale) }
            stale.aggregate.pendingEvents.size shouldBe 1
            repository
                .find(stale.aggregate.id)
                ?.aggregate
                ?.execution
                ?.startedAt shouldBe at
            eventCount() shouldBe 1
        }

        test("a surrounding rollback retains events and rolls back the outbox and row together") {
            val stored = repository.insert(job("rollback"))
            stored.aggregate.claim(at)
            transactions.executeWithoutResult { tx ->
                repository.update(stored)
                stored.aggregate.pendingEvents.size shouldBe 1
                tx.setRollbackOnly()
            }
            eventCount() shouldBe 0
            stored.aggregate.pendingEvents.size shouldBe 1
            repository
                .find(stored.aggregate.id)
                ?.aggregate
                ?.execution
                ?.status shouldBe AIJobStatus.PENDING
            repository.update(stored)
            stored.aggregate.pendingEvents.size shouldBe 0
            eventCount() shouldBe 1
        }

        test("successive saves in a single transaction stage each event once") {
            val initial = repository.insert(job("two"))
            transactions.executeWithoutResult {
                initial.aggregate.claim(at)
                val next = repository.update(initial)
                next.aggregate.fail(Code("retry"), at)
                repository.update(next)
                next.aggregate.pendingEvents.size shouldBe 2
            }
            initial.aggregate.pendingEvents.size shouldBe 0
            eventCount() shouldBe 2
            val restored = checkNotNull(repository.find(initial.aggregate.id)).aggregate
            restored.execution shouldBe initial.aggregate.execution
            restored.pendingEvents.size shouldBe 0
        }

        test("multiple writes and their events roll back on the second stale root") {
            val first = repository.insert(job("first"))
            val second = repository.insert(job("second"))
            val winner = checkNotNull(repository.find(second.aggregate.id))
            winner.aggregate.claim(at)
            repository.update(winner)
            first.aggregate.claim(at)
            second.aggregate.claim(at)
            shouldThrow<OptimisticLockingFailureException> {
                atomic.execute {
                    repository.update(first)
                    repository.update(second)
                }
            }
            val initial = checkNotNull(repository.find(first.aggregate.id))
            initial.aggregate.execution.status shouldBe AIJobStatus.PENDING
            initial.version shouldBe first.version
            first.aggregate.pendingEvents.size shouldBe 1
            eventCount() shouldBe 1
        }

        test("progress and cancellation survive reload and prevent another claim") {
            val pending = repository.insert(job("cancel"))
            val running = checkNotNull(repository.claimNext(at))
            val progress = AIProgress(Code("frames"), 2, 4, at.plusSeconds(1))
            running.aggregate.reportProgress(running.aggregate.request().attempt, progress)
            repository.update(running)
            val restored = checkNotNull(repository.find(pending.aggregate.id))
            restored.aggregate.execution.progress shouldBe progress
            restored.aggregate.cancel(Code("withdrawn"), at.plusSeconds(2))
            val saved = atomic.execute { repository.update(restored) }
            val finalJob = checkNotNull(repository.find(saved.aggregate.id)).aggregate
            finalJob.execution shouldBe restored.aggregate.execution
            finalJob.execution.status shouldBe AIJobStatus.CANCELLED
            finalJob.pendingEvents.size shouldBe 0
            repository.claimNext(at.plusSeconds(4)) shouldBe null
            eventCount() shouldBe 3
        }

        test("two concurrent claimers receive a single pending job at most once") {
            repository.insert(job("single"))
            repository.insert(job("deferred", 99, scheduled = at.plusNanos(1)))
            val gate = CountDownLatch(1)
            Executors.newFixedThreadPool(2).use { workers ->
                val results =
                    List(2) {
                        workers.submit<String?> {
                            gate.await(5, TimeUnit.SECONDS)
                            repository
                                .claimNext(at)
                                ?.aggregate
                                ?.id
                                ?.value
                        }
                    }
                gate.countDown()
                results.mapNotNull { it.get(15, TimeUnit.SECONDS) } shouldBe listOf("single")
            }
            eventCount() shouldBe 1
        }
    })
