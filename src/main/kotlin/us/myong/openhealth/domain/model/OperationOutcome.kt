package us.myong.openhealth.domain.model

public typealias OperationOutcomeId = Id<OperationOutcome>

public enum class OperationSeverity { FATAL, ERROR, WARNING, INFORMATION }

public data class OperationIssue(
    public val severity: OperationSeverity,
    public val code: Code,
    public val details: CodeableConcept? = null,
    public val expressions: ImmutableList<String> = immutableListOf(),
) {
    public val issueType: IssueType = code.requireBinding(IssueType.entries)
}

public class OperationOutcome(
    id: OperationOutcomeId = OperationOutcomeId(),
    public val issues: ImmutableList<OperationIssue>,
) : AggregateRoot<OperationOutcome>(id) {
    init {
        require(issues.isNotEmpty())
    }

    public val hasErrors: Boolean
        get() = issues.any { it.severity == OperationSeverity.ERROR || it.severity == OperationSeverity.FATAL }
}
