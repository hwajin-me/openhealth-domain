package us.myong.openhealth.domain.model

public typealias VerificationResultId = Id<VerificationResult>

public enum class VerificationStatus(
    wire: String,
) : BoundCode {
    ATTESTED("attested"),
    VALIDATED("validated"),
    IN_PROCESS("in-process"),
    REQUIRED("req-revalid"),
    VALIDATION_FAILED("val-fail"),
    REVALIDATION_FAILED("reval-fail"),
    ;

    override val code: Code = Code(wire)
}

public class VerificationResult(
    id: VerificationResultId = VerificationResultId(),
    public val targets: ImmutableList<RecordLink<*>>,
    public val status: VerificationStatus,
    public val statusDate: ClinicalTime? = null,
    public val validatedBy: OrganizationId? = null,
    public val lastPerformed: ClinicalTime? = null,
    public val nextScheduled: ClinicalDate? = null,
    public val sources: ImmutableList<Identifier> = immutableListOf(),
) : AggregateRoot<VerificationResult>(id) {
    init {
        require(targets.isNotEmpty())
    }
}
