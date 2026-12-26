package us.myong.openhealth.domain.model

public typealias AppointmentResponseId = Id<AppointmentResponse>

public class AppointmentResponse(
    id: AppointmentResponseId = AppointmentResponseId(),
    public val appointmentId: AppointmentId,
    public val actor: RecordLink<*>,
    public val status: ParticipationStatus,
    public val proposedTime: TimeWindow? = null,
    public val comment: String? = null,
    public val roles: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<AppointmentResponse>(id) {
    init {
        actor.requireAppointmentActor()
        require(comment == null || comment.isNotBlank())
    }
}
