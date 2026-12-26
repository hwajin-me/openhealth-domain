package us.myong.openhealth.domain.model

public typealias AppointmentScheduleId = Id<AppointmentSchedule>

public class AppointmentSchedule(
    id: AppointmentScheduleId = AppointmentScheduleId(),
    public val actors: ImmutableList<RecordLink<*>>,
    public val active: Boolean? = null,
    public val planningHorizon: ClinicalPeriod? = null,
    public val serviceTypes: ImmutableList<CodeableConcept> = immutableListOf(),
    public val specialties: ImmutableList<CodeableConcept> = immutableListOf(),
    public val comment: String? = null,
) : AggregateRoot<AppointmentSchedule>(id) {
    init {
        require(actors.isNotEmpty())
        require(comment == null || comment.isNotBlank())
        require(actors.distinct().size == actors.size)
        actors.forEach { it.requireAppointmentActor() }
    }
}
