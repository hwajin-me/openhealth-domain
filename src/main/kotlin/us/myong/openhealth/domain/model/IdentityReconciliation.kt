package us.myong.openhealth.domain.model

import java.util.UUID

public typealias IdentityReconciliationId = Id<IdentityReconciliation>

@JvmInline
public value class MemberId(
    public val value: String,
) {
    public constructor(uuid: UUID = UUID.randomUUID()) : this(uuid.toString())

    public val uuid: UUID? get() = value.canonicalUuid()

    init {
        require(value.isNotBlank() && value == value.trim())
    }
}

/** One upstream identity can acquire several exchange IDs over time. */
public data class SourceIdentity(
    public val provider: Namespace,
    public val personId: Identifier,
    public val exchangeId: String,
) {
    init {
        require(exchangeId.isNotBlank())
    }

    public fun requiresReviewAgainst(other: SourceIdentity): Boolean =
        provider == other.provider &&
            personId.system == other.personId.system &&
            personId.value == other.personId.value &&
            exchangeId != other.exchangeId
}

public enum class IdentityState { UNMATCHED, CANDIDATE, LINKED, MERGED, SPLIT_PENDING, SPLIT }

public data class IdentityDecision(
    public val state: IdentityState,
    public val patientId: PatientId,
    public val context: ActionContext,
    public val reason: CodeableConcept,
)

public data class IdentityDecisionRecorded(
    override val aggregateId: IdentityReconciliationId,
    public val memberId: MemberId,
    public val decision: IdentityDecision,
) : DomainEvent<IdentityReconciliation>

public class IdentityReconciliation(
    id: IdentityReconciliationId = IdentityReconciliationId(),
    public val memberId: MemberId,
    public val identity: SourceIdentity,
) : AggregateRoot<IdentityReconciliation>(id) {
    public var history: ImmutableList<IdentityDecision> = immutableListOf()
        private set

    public val state: IdentityState get() = history.lastOrNull()?.state ?: IdentityState.UNMATCHED

    public val linkedPatient: PatientId?
        get() =
            when (state) {
                IdentityState.UNMATCHED, IdentityState.CANDIDATE -> null
                else -> history.last().patientId
            }

    public fun propose(
        candidate: PatientId,
        context: ActionContext,
        reason: CodeableConcept,
    ) {
        check(state == IdentityState.UNMATCHED)
        record(IdentityState.CANDIDATE, candidate, context, reason)
    }

    public fun confirm(
        context: ActionContext,
        reason: CodeableConcept,
    ) {
        check(state == IdentityState.CANDIDATE)
        record(IdentityState.LINKED, history.last().patientId, context, reason)
    }

    public fun rejectCandidate(
        context: ActionContext,
        reason: CodeableConcept,
    ) {
        check(state == IdentityState.CANDIDATE)
        record(IdentityState.UNMATCHED, history.last().patientId, context, reason)
    }

    public fun mergeInto(
        canonical: PatientId,
        context: ActionContext,
        reason: CodeableConcept,
    ) {
        check(state == IdentityState.LINKED || state == IdentityState.SPLIT)
        require(canonical != linkedPatient)
        record(IdentityState.MERGED, canonical, context, reason)
    }

    public fun requestSplit(
        context: ActionContext,
        reason: CodeableConcept,
    ) {
        check(state == IdentityState.MERGED)
        record(IdentityState.SPLIT_PENDING, history.last().patientId, context, reason)
    }

    public fun confirmSplit(
        context: ActionContext,
        reason: CodeableConcept,
    ) {
        check(state == IdentityState.SPLIT_PENDING)
        val original = history.last { it.state == IdentityState.LINKED || it.state == IdentityState.SPLIT }
        record(IdentityState.SPLIT, original.patientId, context, reason)
    }

    public fun cancelSplit(
        context: ActionContext,
        reason: CodeableConcept,
    ) {
        check(state == IdentityState.SPLIT_PENDING)
        record(IdentityState.MERGED, history.last().patientId, context, reason)
    }

    private fun record(
        state: IdentityState,
        patient: PatientId,
        context: ActionContext,
        reason: CodeableConcept,
    ) {
        if (state != IdentityState.CANDIDATE) {
            context.requireHuman()
        }
        require(history.none { it.context.requestId == context.requestId })
        require(history.lastOrNull()?.let { context.recordedAt >= it.context.recordedAt } != false)
        val decision = IdentityDecision(state, patient, context, reason)
        history = ImmutableList(history + decision)
        record(IdentityDecisionRecorded(id, memberId, decision))
    }
}
