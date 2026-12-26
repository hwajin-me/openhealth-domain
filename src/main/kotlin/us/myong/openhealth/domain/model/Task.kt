package us.myong.openhealth.domain.model

public typealias TaskId = Id<Task>

public enum class TaskIntent {
    UNKNOWN,
    PROPOSAL,
    PLAN,
    ORDER,
    ORIGINAL_ORDER,
    REFLEX_ORDER,
    FILLER_ORDER,
    INSTANCE_ORDER,
    OPTION,
}

public enum class TaskStatus {
    DRAFT,
    REQUESTED,
    RECEIVED,
    ACCEPTED,
    REJECTED,
    READY,
    CANCELLED,
    IN_PROGRESS,
    ON_HOLD,
    FAILED,
    COMPLETED,
    ENTERED_IN_ERROR,
}

public class Task(
    id: TaskId = TaskId(),
    public val intent: TaskIntent,
    status: TaskStatus,
    public val code: CodeableConcept,
    public val patientId: PatientId? = null,
    public val focus: RecordLink<*>? = null,
    public val requester: RecordLink<*>? = null,
    owner: RecordLink<*>? = null,
    public val priority: RequestPriority? = null,
    public val due: ClinicalPeriod? = null,
    outputs: ImmutableList<RecordLink<*>> = immutableListOf(),
    reason: CodeableConcept? = null,
) : AggregateRoot<Task>(id) {
    /** Adapt the shared request intent only when the task vocabulary has an equivalent. */
    public constructor(
        id: TaskId = TaskId(),
        intent: RequestIntent,
        status: TaskStatus,
        code: CodeableConcept,
        patientId: PatientId? = null,
        focus: RecordLink<*>? = null,
        requester: RecordLink<*>? = null,
        owner: RecordLink<*>? = null,
        priority: RequestPriority? = null,
        due: ClinicalPeriod? = null,
        outputs: ImmutableList<RecordLink<*>> = immutableListOf(),
        reason: CodeableConcept? = null,
    ) : this(
        id,
        TaskIntent.valueOf(intent.name),
        status,
        code,
        patientId,
        focus,
        requester,
        owner,
        priority,
        due,
        outputs,
        reason,
    )

    init {
        require(status != TaskStatus.IN_PROGRESS || owner != null)
    }

    public var status: TaskStatus = status
        private set

    public var owner: RecordLink<*>? = owner
        private set

    public var outputs: ImmutableList<RecordLink<*>> = outputs
        private set

    public var reason: CodeableConcept? = reason
        private set

    public fun accept(assignee: RecordLink<*>) {
        check(status == TaskStatus.REQUESTED || status == TaskStatus.RECEIVED)
        require(owner == null || owner == assignee)
        owner = assignee
        status = TaskStatus.ACCEPTED
    }

    public fun start() {
        check(owner != null && status in setOf(TaskStatus.ACCEPTED, TaskStatus.READY, TaskStatus.ON_HOLD))
        status = TaskStatus.IN_PROGRESS
    }

    public fun complete(results: ImmutableList<RecordLink<*>>) {
        check(status == TaskStatus.IN_PROGRESS)
        outputs = results
        status = TaskStatus.COMPLETED
    }

    public fun fail(cause: CodeableConcept) {
        check(status == TaskStatus.IN_PROGRESS)
        reason = cause
        status = TaskStatus.FAILED
    }
}
