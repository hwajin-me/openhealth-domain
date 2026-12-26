package us.myong.openhealth.domain.model

import java.time.OffsetDateTime

public typealias VisitQueueId = Id<VisitQueue>

public enum class QueueStatus { WAITING, CALLED, SEEN, LEFT }

public data class QueueEntry(
    public val encounterId: EncounterId,
    public val patientId: PatientId,
    public val arrived: OffsetDateTime,
    public val status: QueueStatus,
    public val calledAt: OffsetDateTime? = null,
    public val attending: PractitionerRoleId? = null,
) {
    init {
        require((calledAt == null) == (attending == null))
        require(calledAt == null || !calledAt.isBefore(arrived))
        if (status == QueueStatus.WAITING) require(calledAt == null)
        if (status == QueueStatus.CALLED || status == QueueStatus.SEEN) require(calledAt != null)
    }
}

/** A clinic chooses the next encounter explicitly. Arrival order alone never decides clinical priority. */
public class VisitQueue(
    id: VisitQueueId = VisitQueueId(),
    public val service: HealthcareServiceId,
    public val location: LocationId,
) : AggregateRoot<VisitQueue>(id) {
    private val visits = linkedMapOf<EncounterId, QueueEntry>()

    public val entries: ImmutableList<QueueEntry> get() = ImmutableList(visits.values)

    public fun checkIn(
        encounter: Encounter,
        at: OffsetDateTime,
    ) {
        require(encounter.status == EncounterStatus.ARRIVED || encounter.status == EncounterStatus.TRIAGED)
        check(encounter.id !in visits)
        visits[encounter.id] = QueueEntry(encounter.id, encounter.patientId, at, QueueStatus.WAITING)
    }

    public fun call(
        id: EncounterId,
        role: PractitionerRoleId,
        at: OffsetDateTime,
    ) {
        val entry = checkNotNull(visits[id])
        check(entry.status == QueueStatus.WAITING)
        visits[id] = entry.copy(status = QueueStatus.CALLED, calledAt = at, attending = role)
    }

    public fun markSeen(id: EncounterId) {
        val entry = checkNotNull(visits[id])
        check(entry.status == QueueStatus.CALLED)
        visits[id] = entry.copy(status = QueueStatus.SEEN)
    }

    public fun leave(id: EncounterId) {
        val entry = checkNotNull(visits[id])
        check(entry.status == QueueStatus.WAITING || entry.status == QueueStatus.CALLED)
        visits[id] = entry.copy(status = QueueStatus.LEFT)
    }
}
