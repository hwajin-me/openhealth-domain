package us.myong.openhealth.domain.model

import java.time.OffsetDateTime

public typealias BedBoardId = Id<BedBoard>

public data class BedOccupancy(
    public val stayId: InpatientStayId,
    public val encounterId: EncounterId,
    public val patientId: PatientId,
)

/** The board and stay must be persisted in one transaction by the admission adapter. */
public class BedBoard(
    id: BedBoardId = BedBoardId(),
    public val facility: OrganizationId,
    public val beds: ImmutableList<LocationId>,
) : AggregateRoot<BedBoard>(id) {
    private val occupants = mutableMapOf<LocationId, BedOccupancy>()
    private val releasedAt = mutableMapOf<LocationId, OffsetDateTime>()
    private val admissions = mutableSetOf<InpatientStayId>()

    init {
        require(beds.isNotEmpty() && beds.distinct().size == beds.size)
    }

    public fun occupant(bed: LocationId): BedOccupancy? {
        require(bed in beds)
        return occupants[bed]
    }

    public fun admit(
        stayId: InpatientStayId = InpatientStayId(),
        encounter: Encounter,
        bed: LocationId,
        at: OffsetDateTime,
    ): InpatientStay {
        require(encounter.serviceProvider == null || encounter.serviceProvider == facility)
        require(encounter.status == EncounterStatus.IN_PROGRESS)
        require(encounter.period?.start?.let { !ClinicalTime.At(at).precedes(it) } != false)
        check(stayId !in admissions)
        check(occupants.values.none { it.patientId == encounter.patientId || it.encounterId == encounter.id })
        checkFree(bed, at)
        val stay = InpatientStay(stayId, encounter.id, encounter.patientId, bed, at)
        occupants[bed] = BedOccupancy(stayId, encounter.id, encounter.patientId)
        admissions.add(stayId)
        return stay
    }

    public fun transfer(
        stay: InpatientStay,
        to: LocationId,
        at: OffsetDateTime,
    ) {
        val from = currentBed(stay)
        checkFree(to, at)
        stay.transfer(to, at)
        occupants[to] = occupants.getValue(from)
        occupants.remove(from)
        releasedAt[from] = at
    }

    public fun discharge(
        stay: InpatientStay,
        at: OffsetDateTime,
        disposition: CodeableConcept,
    ): PatientDischarged {
        val bed = currentBed(stay)
        val event = stay.discharge(at, disposition)
        occupants.remove(bed)
        releasedAt[bed] = at
        return event
    }

    private fun currentBed(stay: InpatientStay): LocationId {
        val bed = stay.assignments.last().bed
        check(occupants[bed] == BedOccupancy(stay.id, stay.encounterId, stay.patientId))
        return bed
    }

    private fun checkFree(
        bed: LocationId,
        at: OffsetDateTime,
    ) {
        require(bed in beds)
        check(bed !in occupants)
        require(releasedAt[bed]?.isAfter(at) != true)
    }
}
