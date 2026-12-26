package us.myong.openhealth.domain.model

public typealias ProcedureId = Id<Procedure>

public enum class ProcedureStatus {
    PREPARATION,
    IN_PROGRESS,
    NOT_DONE,
    ON_HOLD,
    STOPPED,
    COMPLETED,
    ENTERED_IN_ERROR,
    UNKNOWN,
}

public data class ProcedurePerformer(
    public val actor: CareProvider,
    public val function: CodeableConcept? = null,
)

public class Procedure(
    id: ProcedureId = ProcedureId(),
    public val patientId: PatientId,
    public val code: CodeableConcept,
    public val status: ProcedureStatus,
    public val performed: ClinicalTiming? = null,
    public val statusReason: CodeableConcept? = null,
    public val encounterId: EncounterId? = null,
    public val basedOn: ServiceRequestId? = null,
    public val performers: ImmutableList<ProcedurePerformer> = immutableListOf(),
    public val location: LocationId? = null,
    public val reasons: ImmutableList<ConditionId> = immutableListOf(),
    public val bodySites: ImmutableList<CodeableConcept> = immutableListOf(),
    public val outcome: CodeableConcept? = null,
    public val complications: ImmutableList<CodeableConcept> = immutableListOf(),
    public val reports: ImmutableList<DiagnosticReportId> = immutableListOf(),
) : AggregateRoot<Procedure>(id) {
    init {
        if (status == ProcedureStatus.NOT_DONE) {
            require(outcome == null && complications.isEmpty()) { "An unperformed procedure has no clinical outcome" }
        }
    }
}
