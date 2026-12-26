package us.myong.openhealth.domain.model

import java.time.Instant

public typealias AuditEventId = Id<AuditEvent>

public enum class AuditAction(
    wire: String,
) : BoundCode {
    CREATE("C"),
    READ("R"),
    UPDATE("U"),
    DELETE("D"),
    EXECUTE("E"),
    ;

    override val code: Code = Code(wire)
}

public enum class AuditOutcome(
    wire: String,
) : BoundCode {
    SUCCESS("0"),
    MINOR_FAILURE("4"),
    SERIOUS_FAILURE("8"),
    MAJOR_FAILURE("12"),
    ;

    override val code: Code = Code(wire)
}

public data class AuditAgent(
    public val who: RecordLink<*>,
    public val requestor: Boolean,
    public val role: CodeableConcept? = null,
)

public class AuditEvent(
    id: AuditEventId = AuditEventId(),
    public val type: Coding,
    public val action: AuditAction,
    public val recorded: Instant,
    public val agents: ImmutableList<AuditAgent>,
    public val source: RecordLink<*>,
    public val outcome: AuditOutcome,
    public val patientId: PatientId? = null,
    public val entities: ImmutableList<RecordVersion> = immutableListOf(),
    public val purpose: Coding? = null,
    public val requestId: Identifier? = null,
    public val reason: CodeableConcept? = null,
) : AggregateRoot<AuditEvent>(id) {
    init {
        require(agents.isNotEmpty())
    }
}
