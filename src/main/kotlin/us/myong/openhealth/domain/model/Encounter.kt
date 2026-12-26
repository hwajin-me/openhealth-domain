package us.myong.openhealth.domain.model

public typealias EncounterId = Id<Encounter>

public enum class EncounterStatus(
    wire: String,
) : BoundCode {
    PLANNED("planned"),
    ARRIVED("arrived"),
    TRIAGED("triaged"),
    IN_PROGRESS("in-progress"),
    ON_LEAVE("onleave"),
    FINISHED("finished"),
    CANCELLED("cancelled"),
    ENTERED_IN_ERROR("entered-in-error"),
    UNKNOWN("unknown"),
    ;

    override val code: Code = Code(wire)
}

public data class EncounterParticipant(
    public val individual: CareProvider,
    public val roles: ImmutableList<CodeableConcept> = immutableListOf(),
    public val period: ClinicalPeriod? = null,
)

public data class EncounterDiagnosis(
    public val condition: ConditionId,
    public val use: CodeableConcept? = null,
    public val rank: Int? = null,
) {
    init {
        require(rank == null || rank > 0)
    }
}

public data class EncounterFinished(
    public val encounterId: EncounterId,
    public val patientId: PatientId,
    public val endedAt: ClinicalTime,
) : DomainEvent<Encounter> {
    override val aggregateId: EncounterId get() = encounterId
}

public class Encounter(
    id: EncounterId = EncounterId(),
    public val patientId: PatientId,
    public val classification: Coding,
    status: EncounterStatus = EncounterStatus.PLANNED,
    period: ClinicalPeriod? = null,
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    public val types: ImmutableList<CodeableConcept> = immutableListOf(),
    public val reasons: ImmutableList<CodeableConcept> = immutableListOf(),
    public val participants: ImmutableList<EncounterParticipant> = immutableListOf(),
    public val diagnoses: ImmutableList<EncounterDiagnosis> = immutableListOf(),
    public val locations: ImmutableList<LocationId> = immutableListOf(),
    public val serviceProvider: OrganizationId? = null,
    public val partOf: EncounterId? = null,
) : AggregateRoot<Encounter>(id) {
    init {
        require(partOf != id)
    }

    public var status: EncounterStatus = status
        private set

    public var period: ClinicalPeriod? = period
        private set

    public var cancellationReason: CodeableConcept? = null
        private set

    public fun arrive() {
        check(status == EncounterStatus.PLANNED)
        status = EncounterStatus.ARRIVED
    }

    public fun start(at: ClinicalTime) {
        check(
            status == EncounterStatus.PLANNED || status == EncounterStatus.ARRIVED || status == EncounterStatus.TRIAGED,
        )
        period = ClinicalPeriod(start = at)
        status = EncounterStatus.IN_PROGRESS
    }

    public fun finish(at: ClinicalTime): EncounterFinished {
        check(status == EncounterStatus.IN_PROGRESS || status == EncounterStatus.ON_LEAVE)
        period = ClinicalPeriod(period?.start, at)
        status = EncounterStatus.FINISHED
        return record(EncounterFinished(id, patientId, at))
    }

    public fun cancel() {
        check(status == EncounterStatus.PLANNED || status == EncounterStatus.ARRIVED)
        status = EncounterStatus.CANCELLED
    }

    public fun cancel(reason: CodeableConcept) {
        check(status in setOf(EncounterStatus.PLANNED, EncounterStatus.ARRIVED, EncounterStatus.IN_PROGRESS))
        cancellationReason = reason
        status = EncounterStatus.CANCELLED
    }
}
