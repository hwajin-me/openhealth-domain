package us.myong.openhealth.domain.model

public typealias DetectedIssueId = Id<DetectedIssue>

public enum class IssueSeverity { HIGH, MODERATE, LOW }

public data class Mitigation(
    public val action: CodeableConcept,
    public val author: CareProvider,
    public val date: ClinicalTime,
)

public class DetectedIssue(
    id: DetectedIssueId = DetectedIssueId(),
    public val status: ObservationStatus,
    public val patientId: PatientId? = null,
    public val code: CodeableConcept? = null,
    public val severity: IssueSeverity? = null,
    public val implicated: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val detail: String? = null,
    public val mitigations: ImmutableList<Mitigation> = immutableListOf(),
) : AggregateRoot<DetectedIssue>(id) {
    init {
        require(detail == null || detail.isNotBlank())
    }
}
