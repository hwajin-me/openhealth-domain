package us.myong.openhealth.domain.model

import java.time.Instant

public enum class ActorType { LOCAL_USER, OPERATOR, CONNECTOR, BATCH_WORKER, AI_JOB, SYSTEM }

public enum class RecordSource {
    MANUAL,
    FHIR_BUNDLE,
    PROVIDER_IMPORT,
    APPLE_HEALTH,
    DOCUMENT_PARSE,
    AI_GENERATED,
    PAYMENT_STATEMENT,
}

public data class ActionContext(
    public val requestId: Identifier,
    public val actorType: ActorType,
    public val actorId: Identifier,
    public val source: RecordSource,
    public val occurredAt: Instant,
    public val recordedAt: Instant,
    public val sourceRef: Identifier? = null,
) {
    init {
        require(source == RecordSource.MANUAL || sourceRef != null)
    }

    internal fun requireHuman() {
        require(actorType == ActorType.OPERATOR || actorType == ActorType.LOCAL_USER) { "Human decision required" }
    }
}

public enum class RecordState { CURRENT, HIDDEN, VOIDED, ENTERED_IN_ERROR }

public enum class RecordChange { CREATED, AMENDED, HIDDEN, RESTORED, VOIDED, MARKED_IN_ERROR }

public data class RecordRevision(
    public val target: RecordVersion,
    public val patientId: PatientId,
    public val action: RecordChange,
    public val context: ActionContext,
    public val reason: CodeableConcept? = null,
) {
    init {
        require(action == RecordChange.CREATED || reason != null)
        require((action == RecordChange.CREATED) == (target.version == 1L))
        target.requirePatient(patientId)
        if (action == RecordChange.VOIDED || action == RecordChange.MARKED_IN_ERROR) context.requireHuman()
    }
}

/** Append-only legal history. Each version points at an immutable content snapshot held by an adapter. */
public class RecordHistory(
    public val record: RecordLink<*>,
    public val patientId: PatientId,
    created: ActionContext,
    public val category: CodeableConcept,
    public val sensitive: Boolean,
) {
    public var revisions: ImmutableList<RecordRevision> =
        immutableListOf(RecordRevision(RecordVersion(record, 1), patientId, RecordChange.CREATED, created))
        private set

    public var state: RecordState = RecordState.CURRENT
        private set

    public fun change(
        expectedVersion: Long,
        action: RecordChange,
        context: ActionContext,
        reason: CodeableConcept,
    ): RecordRevision {
        val previous = revisions.last()
        check(previous.target.version == expectedVersion) { "Stale record version" }
        check(state == RecordState.CURRENT || state == RecordState.HIDDEN)
        require(revisions.none { it.context.requestId == context.requestId })
        require(context.recordedAt >= previous.context.recordedAt)
        val next =
            when (action) {
                RecordChange.CREATED -> error("Record already exists")
                RecordChange.AMENDED -> state
                RecordChange.HIDDEN -> {
                    check(state == RecordState.CURRENT)
                    RecordState.HIDDEN
                }
                RecordChange.RESTORED -> {
                    check(state == RecordState.HIDDEN)
                    RecordState.CURRENT
                }
                RecordChange.VOIDED -> RecordState.VOIDED
                RecordChange.MARKED_IN_ERROR -> RecordState.ENTERED_IN_ERROR
            }
        val revision = RecordRevision(RecordVersion(record, expectedVersion + 1), patientId, action, context, reason)
        revisions = ImmutableList(revisions + revision)
        state = next
        return revision
    }
}
