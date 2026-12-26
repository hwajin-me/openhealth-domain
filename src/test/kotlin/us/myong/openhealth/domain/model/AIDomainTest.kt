package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.port.AIAnalysisProvider
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant

class AIDomainTest :
    FunSpec({

        val now = Instant.parse("2025-01-01T03:04:05Z")
        val patient = PatientId("p")
        val model = AIModel(Code("sandbox"), "example", "v1")
        val input = AIInputReference(patient, Namespace("urn:example:input"), Code("snapshot"))
        val evidence = AnalysisEvidence(patient, RecordVersion(Patient(patient).reference(), 1))
        val jobId = AIAnalysisJobId("job")
        val reason = CodeableConcept(text = "Synthetic review")

        fun job() = AIAnalysisJob(jobId, patient, Code("timeline"), model, input, now)

        fun artifact(
            owner: PatientId = patient,
            producer: AIModel = model,
            origin: AIAnalysisJobId = jobId,
            created: Instant = now,
            attempt: AIAnalysisAttempt = AIAnalysisAttempt(origin),
        ) = AIAnalysisArtifact(
            AIAnalysisArtifactId("out"),
            owner,
            origin,
            producer,
            created,
            Identifier("output"),
            immutableListOf(AnalysisEvidence(owner, RecordVersion(Patient(owner).reference(), 1))),
            attempt,
        )

        test("the provider sees only a claimed attempt and cannot finish the job itself") {
            val job = job()
            val provider =
                AIAnalysisProvider { request ->
                    request.jobId shouldBe job.id
                    request.analysisType shouldBe job.analysisType
                    request.input shouldBe input
                    request.model shouldBe model
                    request.prompt shouldBe null
                    request.startedAt shouldBe now
                    request.retryCount shouldBe 0
                    artifact()
                }
            shouldThrow<IllegalStateException> { job.request() }
            job.claim(now)
            val result = provider.analyze(job.request())
            job.execution.status shouldBe AIJobStatus.PROCESSING
            job.complete(result, now)
            shouldThrow<IllegalStateException> { job.request() }
        }

        fun decision(
            n: Int,
            status: ReviewStatus = ReviewStatus.ACCEPTED,
        ): ClinicalReviewDecision {
            val context =
                ActionContext(
                    Identifier("req-$n"),
                    ActorType.OPERATOR,
                    Identifier("reviewer"),
                    RecordSource.MANUAL,
                    now,
                    now.plusSeconds(n.toLong()),
                )
            return ClinicalReviewDecision(status, context, reason)
        }

        test("a job is not eligible before its creation or schedule and retries reset only attempt state") {
            val value = job()
            value.eligible(now.minusSeconds(1)) shouldBe false
            value.eligible(now) shouldBe true
            value.claim(now)
            shouldThrow<IllegalStateException> { value.claim(now) }
            shouldThrow<IllegalArgumentException> { value.fail(Code("late"), now.minusSeconds(1)) }
            value.execution.status shouldBe AIJobStatus.PROCESSING
            value.fail(Code("unavailable"), now)
            value.eligible(now) shouldBe false
            value.retry(now, now.plusSeconds(10))
            value.execution shouldBe AIExecution(scheduledAt = now.plusSeconds(10), retryCount = 1)
            shouldThrow<IllegalStateException> { value.claim(now) }
            value.claim(now.plusSeconds(10))
            shouldThrow<IllegalArgumentException> { value.complete(artifact(), now.plusSeconds(11)) }
            val output = artifact(created = now.plusSeconds(11), attempt = value.request().attempt)
            value.complete(output, now.plusSeconds(11))
            value.execution.resultId shouldBe output.id
            value.execution.retryCount shouldBe 1
            shouldThrow<IllegalStateException> { value.retry(now.plusSeconds(12)) }
        }

        test("foreign patient, job, model and future outputs cannot mutate a running job") {
            val value = job()
            value.claim(now)
            listOf(
                artifact(owner = PatientId("other")),
                artifact(producer = model.copy(version = "v2")),
                artifact(origin = AIAnalysisJobId("other")),
                artifact(created = now.plusSeconds(1)),
            ).forEach { wrong ->
                shouldThrow<IllegalArgumentException> { value.complete(wrong, now) }
                value.pendingEvents.size shouldBe 1
                value.execution.status shouldBe AIJobStatus.PROCESSING
            }
            shouldThrow<IllegalArgumentException> {
                AIAnalysisJob(jobId, PatientId("other"), Code("timeline"), model, input, now)
            }
        }

        test("late completion and failure of a timed-out attempt cannot end its replacement") {
            val job = job()
            job.claim(now)
            val initial = job.request()
            job.fail(initial.attempt, Code("timeout"), now.plusSeconds(1))
            job.retry(now.plusSeconds(2))
            job.claim(now.plusSeconds(3))
            val next = job.request()
            val later = now.plusSeconds(4)
            val late = artifact(created = later, attempt = initial.attempt)
            val before = job.pendingEvents
            shouldThrow<IllegalArgumentException> { job.complete(late, later) }
            shouldThrow<IllegalArgumentException> { job.fail(initial.attempt, Code("old"), later) }
            shouldThrow<IllegalArgumentException> { job.fail(Code("untagged"), later) }
            shouldThrow<IllegalArgumentException> { artifact(attempt = AIAnalysisAttempt(AIAnalysisJobId("other"))) }
            job.pendingEvents shouldBe before
            job.execution.status shouldBe AIJobStatus.PROCESSING
            job.complete(artifact(created = later, attempt = next.attempt), later)
            job.execution.status shouldBe AIJobStatus.COMPLETED
            shouldThrow<IllegalStateException> { job.cancel(Code("late"), later) }
        }

        test("progress is idempotent, ordered per phase and cleared on retry") {
            val job = job()
            job.claim(now)
            val attempt = job.request().attempt
            val progress = AIProgress(Code("images"), 2, 4, now.plusSeconds(2))
            job.reportProgress(attempt, progress)
            job.reportProgress(attempt, progress)
            job.pendingEvents.size shouldBe 2
            shouldThrow<IllegalArgumentException> { job.reportProgress(attempt, progress.copy(completed = 1)) }
            shouldThrow<IllegalArgumentException> { job.reportProgress(attempt, progress.copy(recordedAt = now)) }
            shouldThrow<IllegalArgumentException> { job.cancel(Code("early"), now) }
            shouldThrow<IllegalArgumentException> { progress.copy(completed = 5) }
            job.fail(attempt, Code("timeout"), now.plusSeconds(3))
            job.retry(now.plusSeconds(4))
            job.execution.progress shouldBe null
            job.cancel(Code("withdrawn"), now.plusSeconds(4))
            job.eligible(now.plusSeconds(5)) shouldBe false
            shouldThrow<IllegalStateException> { job.claim(now.plusSeconds(5)) }
        }

        test("impossible persisted job states are rejected") {
            shouldThrow<IllegalArgumentException> { AIExecution(AIJobStatus.COMPLETED) }
            shouldThrow<IllegalArgumentException> { AIExecution(AIJobStatus.PROCESSING) }
            shouldThrow<IllegalArgumentException> {
                AIExecution(
                    AIJobStatus.FAILED,
                    startedAt = now,
                    completedAt = now,
                )
            }
            shouldThrow<IllegalArgumentException> { AIExecution(error = Code("bad")) }
            shouldThrow<IllegalArgumentException> { AIExecution(retryCount = -1) }
            shouldThrow<IllegalArgumentException> { AIModel(Code("provider"), " ") }
        }

        test("the aggregate only acknowledges the exact committed event prefix") {
            val value = job()
            value.claim(now)
            val first = value.pendingEvents
            value.fail(Code("timeout"), now)
            val event = first.single() as AIJobStatusChanged
            event.aggregateId shouldBe jobId
            event.previous shouldBe AIExecution()
            (value.pendingEvents.last() as AIJobStatusChanged).previous shouldBe event.execution
            shouldThrow<IllegalArgumentException> { value.acknowledge(listOf(event.copy())) }
            shouldThrow<IllegalArgumentException> { value.acknowledge(value.pendingEvents.reversed()) }
            value.acknowledge(first)
            value.pendingEvents.size shouldBe 1
            first.size shouldBe 1
            value.acknowledge(value.pendingEvents)
            value.pendingEvents.isEmpty() shouldBe true
            (value as Any == Patient(PatientId(jobId.value))) shouldBe false
            value shouldBe job()
        }

        test("progress bursts retain immutable snapshots across partial acknowledgements and new events") {
            val job = job()
            job.claim(now)
            val attempt = job.request().attempt

            fun progress(completed: Int) {
                job.reportProgress(attempt, AIProgress(Code("synthetic"), completed, 4096, now))
            }
            (1..2048).forEach(::progress)
            val prefix = job.pendingEvents
            (2049..3072).forEach(::progress)
            val all = job.pendingEvents
            job.acknowledge(prefix)
            (3073..4096).forEach(::progress)
            job.acknowledge(all.drop(prefix.size))
            prefix.size shouldBe 2049
            all.size shouldBe 3073
            val remaining = job.pendingEvents
            remaining.size shouldBe 1024
            (remaining.first() as AIJobStatusChanged).execution.progress?.completed shouldBe 3073
            (remaining.last() as AIJobStatusChanged).execution.progress?.completed shouldBe 4096
            shouldThrow<IllegalArgumentException> { job.acknowledge(prefix.take(1)) }
            job.pendingEvents shouldBe remaining
        }

        test("artifact evidence is versioned and cannot cross patients or repeat a source") {
            shouldThrow<IllegalArgumentException> { AnalysisEvidence(PatientId("other"), evidence.source) }
            shouldThrow<IllegalArgumentException> {
                AIAnalysisArtifact(
                    AIAnalysisArtifactId("x"),
                    patient,
                    jobId,
                    model,
                    now,
                    Identifier("out"),
                    immutableListOf(evidence, evidence),
                )
            }
            shouldThrow<IllegalArgumentException> { RecordVersion(Patient(patient).reference(), 0) }
        }

        test("report corrections retain the generated original and require a distinct review request") {
            val report = AIInsightReport(AIInsightReportId("report"), artifact())
            report.approvedContent shouldBe null
            shouldThrow<IllegalArgumentException> { report.review(decision(-1)) }
            shouldThrow<IllegalArgumentException> {
                report.review(decision(1, ReviewStatus.REJECTED), Identifier("correction"))
            }
            report.review(decision(1))
            report.approvedContent shouldBe report.original
            shouldThrow<IllegalArgumentException> { report.review(decision(1)) }
            report.review(decision(2), Identifier("corrected"))
            report.approvedContent shouldBe Identifier("corrected")
            report.original shouldBe Identifier("output")
            report.reviews.first().correction shouldBe null
            report.review(decision(3, ReviewStatus.REJECTED))
            report.approvedContent shouldBe null
            report.pendingEvents.size shouldBe 3
        }

        test("recommendations require same-patient evidence and bounded confidence") {
            val id = AIRecommendationTraceId("trace")
            val report = AIInsightReportId("r")

            fun trace(
                confidence: BigDecimal,
                subject: PatientId = patient,
            ) = AIRecommendationTrace(id, report, subject, reason, immutableListOf(evidence), confidence)
            trace(BigDecimal.ZERO).evidence.single() shouldBe evidence
            trace(BigDecimal.ONE).confidence shouldBe BigDecimal.ONE
            shouldThrow<IllegalArgumentException> { trace(BigDecimal("1.1")) }
            shouldThrow<IllegalArgumentException> { trace(BigDecimal.ZERO, PatientId("other")) }
        }

        test("prompt selection pins an active revision with valid token and variable settings") {
            val settings = AIPromptSettings(model, 128, BigDecimal.ZERO)
            val prompt = AIPrompt(AIPromptId("p"), "Summary", settings, "Synthetic template", 2)
            prompt.select() shouldBe AIPromptRevision(prompt.id, 2)
            prompt.retire()
            shouldThrow<IllegalStateException> { prompt.select() }
            shouldThrow<IllegalArgumentException> { settings.copy(maximumTokens = 0) }
            shouldThrow<IllegalArgumentException> { settings.copy(variables = immutableListOf(Code("x"), Code("x"))) }
            shouldThrow<IllegalArgumentException> { settings.copy(temperature = BigDecimal("-0.01")) }
            shouldThrow<IllegalArgumentException> { AIPromptRevision(prompt.id, 0) }
        }

        test("tool replies match a pending call exactly once and conversation snapshots stay immutable") {
            val chat = AIConversation(AIConversationId("chat"), Identifier("session"), now)
            val ref = Identifier("message")
            val call = Identifier("call")
            val assistant =
                AIMessage(
                    Id("m1"),
                    AIMessageRole.ASSISTANT,
                    ref,
                    now,
                    TokenUsage(10, 12),
                    immutableListOf(call),
                )
            val reply = AIMessage(Id("m2"), AIMessageRole.TOOL, ref, now, respondsTo = call)
            shouldThrow<IllegalArgumentException> { chat.append(reply) }
            chat.append(assistant)
            val before = chat.messages
            shouldThrow<IllegalStateException> { chat.end(now) }
            shouldThrow<IllegalArgumentException> { chat.append(assistant) }
            chat.append(reply)
            shouldThrow<IllegalArgumentException> { chat.append(reply.copy(id = Id("other"))) }
            before.single() shouldBe assistant
            chat.totalTokens shouldBe 22L
            chat.end(now)
            chat.endedAt shouldBe now
            shouldThrow<IllegalStateException> { chat.append(assistant) }
        }

        test("call log durations and token totals cannot be negative or overflow") {
            shouldThrow<IllegalArgumentException> { TokenUsage(-1, 2) }
            shouldThrow<ArithmeticException> { TokenUsage(Long.MAX_VALUE, 1) }
            shouldThrow<IllegalArgumentException> { AICallLog(AICallLogId("l"), model, now, Duration.ofSeconds(-1)) }
            val log = AICallLog(AICallLogId("l"), model, now, Duration.ZERO, jobId, usage = TokenUsage(1, 2))
            log.usage?.total shouldBe 3L
        }
    })
