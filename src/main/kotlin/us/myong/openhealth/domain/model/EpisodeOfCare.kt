package us.myong.openhealth.domain.model

public typealias EpisodeOfCareId = Id<EpisodeOfCare>

public enum class EpisodeStatus(
    wire: String,
) : BoundCode {
    PLANNED("planned"),
    WAITLIST("waitlist"),
    ACTIVE("active"),
    ON_HOLD("onhold"),
    FINISHED("finished"),
    CANCELLED("cancelled"),
    ENTERED_IN_ERROR("entered-in-error"),
    ;

    override val code: Code = Code(wire)
}

public class EpisodeOfCare(
    id: EpisodeOfCareId = EpisodeOfCareId(),
    public val patientId: PatientId,
    status: EpisodeStatus,
    public val period: ClinicalPeriod? = null,
    public val organization: OrganizationId? = null,
    public val manager: CareProvider? = null,
    public val diagnoses: ImmutableList<ConditionId> = immutableListOf(),
    public val careTeams: ImmutableList<CareTeamId> = immutableListOf(),
    public val referrals: ImmutableList<ServiceRequestId> = immutableListOf(),
    public val accounts: ImmutableList<AccountId> = immutableListOf(),
    visits: ImmutableList<EncounterId> = immutableListOf(),
) : AggregateRoot<EpisodeOfCare>(id) {
    init {
        require(visits.distinct().size == visits.size)
    }

    public var status: EpisodeStatus = status
        private set

    public var visits: ImmutableList<EncounterId> = visits
        private set

    public fun include(encounter: Encounter) {
        check(status == EpisodeStatus.ACTIVE)
        require(patientId == encounter.patientId)
        if (encounter.id !in visits) visits = ImmutableList(visits + encounter.id)
    }

    public fun finish() {
        check(status == EpisodeStatus.ACTIVE)
        status = EpisodeStatus.FINISHED
    }
}
