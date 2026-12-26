package us.myong.openhealth.domain.model

import java.time.OffsetDateTime

public typealias InpatientStayId = Id<InpatientStay>

public data class BedAssignment(
    public val bed: LocationId,
    public val from: OffsetDateTime,
    public val until: OffsetDateTime? = null,
) {
    init {
        require(until == null || until.isAfter(from))
    }
}

public data class PatientDischarged(
    public val patientId: PatientId,
    public val encounterId: EncounterId,
    public val whenDischarged: OffsetDateTime,
    public val disposition: CodeableConcept,
)

public data class StayEnded(
    override val aggregateId: InpatientStayId,
    public val discharge: PatientDischarged,
) : DomainEvent<InpatientStay>

public class InpatientStay internal constructor(
    id: InpatientStayId = InpatientStayId(),
    public val encounterId: EncounterId,
    public val patientId: PatientId,
    firstBed: LocationId,
    admitted: OffsetDateTime,
) : AggregateRoot<InpatientStay>(id) {
    public var assignments: ImmutableList<BedAssignment> = immutableListOf(BedAssignment(firstBed, admitted))
        private set

    public var discharge: PatientDischarged? = null
        private set

    internal fun transfer(
        to: LocationId,
        at: OffsetDateTime,
    ) {
        check(discharge == null)
        require(to != assignments.last().bed)
        val closed = assignments.last().copy(until = at)
        assignments = ImmutableList(assignments.dropLast(1) + closed + BedAssignment(to, at))
    }

    internal fun discharge(
        at: OffsetDateTime,
        disposition: CodeableConcept,
    ): PatientDischarged {
        check(discharge == null)
        val closed = assignments.last().copy(until = at)
        val event = PatientDischarged(patientId, encounterId, at, disposition)
        assignments = ImmutableList(assignments.dropLast(1) + closed)
        discharge = event
        record(StayEnded(id, event))
        return event
    }
}
