package us.myong.openhealth.domain.model

public typealias AdverseEventId = Id<AdverseEvent>

public enum class EventActuality { ACTUAL, POTENTIAL }

public class AdverseEvent(
    id: AdverseEventId = AdverseEventId(),
    public val patientId: PatientId,
    public val actuality: EventActuality,
    public val event: CodeableConcept,
    public val occurred: ClinicalTime? = null,
    public val detected: ClinicalTime? = null,
    public val severity: CodeableConcept? = null,
    public val outcome: CodeableConcept? = null,
    public val suspects: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val resultingConditions: ImmutableList<ConditionId> = immutableListOf(),
    public val encounterId: EncounterId? = null,
) : AggregateRoot<AdverseEvent>(id) {
    public val severityLevel: AdverseEventSeverity? =
        severity?.requireBinding(AdverseEventSeverity.system, AdverseEventSeverity.entries)
    public val outcomeType: AdverseEventOutcome? =
        outcome?.requireBinding(AdverseEventOutcome.system, AdverseEventOutcome.entries)
}
