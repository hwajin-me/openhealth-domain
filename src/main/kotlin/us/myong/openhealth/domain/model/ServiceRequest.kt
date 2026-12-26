package us.myong.openhealth.domain.model

public typealias ServiceRequestId = Id<ServiceRequest>

public enum class RequestStatus { DRAFT, ACTIVE, ON_HOLD, REVOKED, COMPLETED, ENTERED_IN_ERROR, UNKNOWN }

public enum class RequestIntent {
    PROPOSAL,
    PLAN,
    DIRECTIVE,
    ORDER,
    ORIGINAL_ORDER,
    REFLEX_ORDER,
    FILLER_ORDER,
    INSTANCE_ORDER,
    OPTION,
}

public enum class RequestPriority { ROUTINE, URGENT, ASAP, STAT }

public class ServiceRequest(
    id: ServiceRequestId = ServiceRequestId(),
    public val patientId: PatientId,
    public val code: CodeableConcept,
    status: RequestStatus,
    public val intent: RequestIntent,
    public val priority: RequestPriority? = null,
    public val doNotPerform: Boolean? = null,
    public val encounterId: EncounterId? = null,
    public val authoredAt: ClinicalTime? = null,
    public val requestedFor: ClinicalTiming? = null,
    public val requester: CareProvider? = null,
    public val performers: ImmutableList<CareProvider> = immutableListOf(),
    public val reasons: ImmutableList<ConditionId> = immutableListOf(),
    public val bodySites: ImmutableList<CodeableConcept> = immutableListOf(),
    public val specimens: ImmutableList<SpecimenId> = immutableListOf(),
) : AggregateRoot<ServiceRequest>(id) {
    public var status: RequestStatus = status
        private set

    public fun activate() {
        check(status == RequestStatus.DRAFT || status == RequestStatus.ON_HOLD)
        status = RequestStatus.ACTIVE
    }

    public fun complete() {
        check(status == RequestStatus.ACTIVE)
        status = RequestStatus.COMPLETED
    }

    public fun revoke() {
        check(status == RequestStatus.ACTIVE || status == RequestStatus.ON_HOLD)
        status = RequestStatus.REVOKED
    }
}
