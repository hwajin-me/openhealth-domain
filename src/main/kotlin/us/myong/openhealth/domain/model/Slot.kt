package us.myong.openhealth.domain.model

public typealias SlotId = Id<Slot>

public enum class SlotStatus { FREE, BUSY, BUSY_UNAVAILABLE, BUSY_TENTATIVE, ENTERED_IN_ERROR }

public class Slot(
    id: SlotId = SlotId(),
    public val scheduleId: AppointmentScheduleId,
    public val window: TimeWindow,
    status: SlotStatus,
    public val serviceTypes: ImmutableList<CodeableConcept> = immutableListOf(),
    public val appointmentType: CodeableConcept? = null,
    public val overbooked: Boolean? = null,
    reservedFor: AppointmentId? = null,
) : AggregateRoot<Slot>(id) {
    init {
        require(reservedFor == null || status == SlotStatus.BUSY)
    }

    public var reservedFor: AppointmentId? = reservedFor
        private set

    public var status: SlotStatus = status
        private set

    internal fun reserve(appointmentId: AppointmentId) {
        check(status == SlotStatus.FREE && overbooked != true)
        reservedFor = appointmentId
        status = SlotStatus.BUSY
    }

    internal fun release(appointmentId: AppointmentId) {
        check(status == SlotStatus.BUSY && reservedFor == appointmentId)
        reservedFor = null
        status = SlotStatus.FREE
    }
}
