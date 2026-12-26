package us.myong.openhealth.domain.model

import java.time.Instant
import java.time.OffsetDateTime

public typealias PersonalProfileId = Id<PersonalProfile>

/** The member is the local owner. Only verified patients can receive imported clinical records. */
public data class PersonalSubject(
    public val memberId: MemberId,
    public val patientId: PatientId,
) {
    internal fun manualSample(
        at: OffsetDateTime,
        id: String,
    ): MeasurementSource = MeasurementSource(Namespace("urn:openhealth:manual"), patientId, at, sampleId = id)
}

public data class ProfileDetails(
    public val nickname: String,
    public val locale: String? = null,
    public val avatar: Namespace? = null,
    public val avatarColor: String? = null,
    public val demographics: Demographics = Demographics(),
    public val bloodType: CodeableConcept? = null,
    public val notes: String? = null,
) {
    init {
        require(nickname.isNotBlank() && nickname.length <= 100)
        require(listOfNotNull(locale, avatarColor, notes).none(String::isBlank))
    }
}

public data class PersonalPatientLinked(
    override val aggregateId: PersonalProfileId,
    public val subject: PersonalSubject,
    public val context: ActionContext,
) : DomainEvent<PersonalProfile>

public data class ProfileActivityChanged(
    override val aggregateId: PersonalProfileId,
    public val active: Boolean,
    public val occurredAt: Instant,
) : DomainEvent<PersonalProfile>

public data class ConnectionRegistration(
    public val provider: PersonalProvider,
    public val connectionId: PersonalConnectionId,
)

/** A trusted persistence snapshot. Public commands must use the profile's transitions. */
public data class PersonalProfileState(
    public val id: PersonalProfileId,
    public val details: ProfileDetails,
    public val patientId: PatientId?,
    public val active: Boolean,
    public val activation: Long,
    public val changedAt: Instant?,
    public val connections: ImmutableList<ConnectionRegistration>,
) {
    init {
        require(activation > 0 && (active || activation > 1))
        require(changedAt != null || (patientId == null && activation == 1L))
        require(patientId != null || connections.isEmpty())
        require(connections.distinctBy { it.connectionId }.size == connections.size)
        require(connections.distinctBy { it.provider }.size == connections.size)
    }
}

/** A standalone profile needs neither a household nor a clinical chart. */
public class PersonalProfile(
    id: PersonalProfileId = PersonalProfileId(),
    details: ProfileDetails,
) : AggregateRoot<PersonalProfile>(id),
    PersonRole {
    override val personDetails: PersonDetails get() = details.demographics.personDetails
    public val memberId: MemberId = MemberId(id.value)
    public var details: ProfileDetails = details
        private set
    public var patientId: PatientId? = null
        private set
    public var active: Boolean = true
        private set
    public var activation: Long = 1
        private set
    public var connections: ImmutableList<ConnectionRegistration> = immutableListOf()
        private set
    private var changedAt: Instant? = null

    public fun snapshot(): PersonalProfileState =
        PersonalProfileState(id, details, patientId, active, activation, changedAt, connections)

    public companion object {
        public fun restore(state: PersonalProfileState): PersonalProfile =
            PersonalProfile(state.id, state.details).apply {
                patientId = state.patientId
                active = state.active
                activation = state.activation
                changedAt = state.changedAt
                connections = state.connections
            }
    }

    public fun revise(details: ProfileDetails) {
        check(active)
        this.details = details
    }

    internal fun applyDetails(
        replacement: PersonDetails,
        approval: PersonDetailsApplied<PersonalProfile>,
    ) {
        revise(details.copy(demographics = details.demographics.withPersonDetails(replacement)))
        record(approval)
    }

    public fun setActive(
        active: Boolean,
        at: Instant,
    ) {
        require(changedAt?.isAfter(at) != true)
        if (active == this.active) return
        if (!active) activation = Math.incrementExact(activation)
        this.active = active
        changedAt = at
        record(ProfileActivityChanged(id, active, at))
    }

    public fun linkLocal(
        patient: Patient,
        context: ActionContext,
    ) {
        require(patient.status == null || patient.status == PatientStatus.ACTIVE)
        bind(patient.id, context)
    }

    public fun link(reconciliation: IdentityReconciliation) {
        require(reconciliation.memberId == memberId)
        require(reconciliation.state in setOf(IdentityState.LINKED, IdentityState.MERGED, IdentityState.SPLIT))
        val decision = reconciliation.history.last()
        bind(decision.patientId, decision.context)
    }

    private fun bind(
        patient: PatientId,
        context: ActionContext,
    ) {
        check(active && patientId == null) { "An existing chart cannot be reassigned" }
        context.requireHuman()
        require(changedAt?.isAfter(context.recordedAt) != true)
        patientId = patient
        changedAt = context.recordedAt
        record(PersonalPatientLinked(id, subject(), context))
    }

    public fun subject(): PersonalSubject {
        check(active) { "Inactive profile" }
        return PersonalSubject(memberId, checkNotNull(patientId) { "Patient link required" })
    }

    /** Reauthorize the original connection after expiry or revocation to keep collection IDs unique. */
    public fun connect(
        id: PersonalConnectionId = PersonalConnectionId(),
        provider: PersonalProvider,
        grant: ConnectionGrant,
    ): PersonalConnection {
        require(connections.none { it.provider == provider || it.connectionId == id })
        requireActiveSince(grant.authorizedAt)
        val connection = PersonalConnection(id, subject(), provider, grant, activation)
        connections = ImmutableList(connections + ConnectionRegistration(provider, id))
        return connection
    }

    internal fun requireOwner(subject: PersonalSubject) {
        require(subject == this.subject()) { "Record belongs to another member or patient" }
    }

    internal fun requireMember(member: MemberId) {
        check(active)
        require(memberId == member) { "Record belongs to another member" }
    }

    internal fun requireActiveSince(at: Instant) {
        check(active && changedAt?.isAfter(at) != true)
    }
}
