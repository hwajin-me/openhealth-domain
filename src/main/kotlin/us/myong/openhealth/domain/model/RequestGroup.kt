package us.myong.openhealth.domain.model

public typealias RequestGroupId = Id<RequestGroup>

public data class RequestAction(
    public val title: String,
    public val request: RecordLink<*>,
    public val timing: ClinicalTiming? = null,
) {
    init {
        require(title.isNotBlank())
    }
}

public class RequestGroup(
    id: RequestGroupId = RequestGroupId(),
    public val status: RequestStatus,
    public val intent: RequestIntent,
    public val patientId: PatientId? = null,
    public val priority: RequestPriority? = null,
    public val authored: ClinicalTime? = null,
    public val author: CareProvider? = null,
    public val actions: ImmutableList<RequestAction> = immutableListOf(),
) : AggregateRoot<RequestGroup>(id)
