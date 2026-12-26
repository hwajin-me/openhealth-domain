package us.myong.openhealth.domain.model

public typealias CommunicationRequestId = Id<CommunicationRequest>

public class CommunicationRequest(
    id: CommunicationRequestId = CommunicationRequestId(),
    public val status: RequestStatus,
    public val patientId: PatientId? = null,
    public val priority: RequestPriority? = null,
    public val recipients: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val payload: ImmutableList<CommunicationContent> = immutableListOf(),
    public val requester: RecordLink<*>? = null,
    public val requestedFor: ClinicalTiming? = null,
    public val reason: CodeableConcept? = null,
    public val doNotPerform: Boolean? = null,
) : AggregateRoot<CommunicationRequest>(id)
