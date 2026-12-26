package us.myong.openhealth.domain.model

import java.time.Instant
import java.time.LocalDate

public typealias PatientId = Id<Patient>

public enum class AdministrativeGender { MALE, FEMALE, OTHER, UNKNOWN }

public enum class PatientStatus { ACTIVE, INACTIVE, ENTERED_IN_ERROR }

public sealed interface VitalStatus {
    public data object Alive : VitalStatus

    public data class Deceased(
        public val whenDied: ClinicalTime? = null,
    ) : VitalStatus
}

public sealed interface MultipleBirth {
    public data object Single : MultipleBirth

    public data class Multiple(
        public val birthOrder: Int? = null,
    ) : MultipleBirth {
        init {
            require(birthOrder == null || birthOrder > 0)
        }
    }
}

public data class PatientContact(
    public val relationships: ImmutableList<CodeableConcept>,
    public val name: PersonName? = null,
    public val contacts: ImmutableList<ContactPoint> = immutableListOf(),
    public val address: Address? = null,
    public val organization: OrganizationId? = null,
    public val period: ClinicalPeriod? = null,
) {
    init {
        require(name != null || contacts.isNotEmpty() || address != null || organization != null)
    }
}

public data class PatientCommunication(
    public val language: CodeableConcept,
    public val preferred: Boolean? = null,
)

public data class Demographics(
    public val names: ImmutableList<PersonName> = immutableListOf(),
    public val gender: AdministrativeGender? = null,
    public val birthDate: ClinicalDate? = null,
    public val vitalStatus: VitalStatus? = null,
    public val multipleBirth: MultipleBirth? = null,
    public val maritalStatus: CodeableConcept? = null,
    public val addresses: ImmutableList<Address> = immutableListOf(),
    public val contacts: ImmutableList<ContactPoint> = immutableListOf(),
    public val communication: ImmutableList<PatientCommunication> = immutableListOf(),
) {
    public val personDetails: PersonDetails
        get() = PersonDetails(names, birthDate, gender, contacts, addresses)

    internal fun withPersonDetails(details: PersonDetails): Demographics =
        copy(
            names = details.names,
            birthDate = details.birthDate,
            gender = details.gender,
            contacts = details.contacts,
            addresses = details.addresses,
        )

    init {
        val death = (vitalStatus as? VitalStatus.Deceased)?.whenDied
        require(birthDate == null || death == null || !death.precedes(ClinicalTime.On(birthDate))) {
            "Death precedes birth"
        }
    }
}

public data class PatientDeactivated(
    public val patientId: PatientId,
    public val occurredAt: Instant,
) : DomainEvent<Patient> {
    override val aggregateId: PatientId get() = patientId
}

public data class PatientReactivated(
    override val aggregateId: PatientId,
    public val context: ActionContext,
) : DomainEvent<Patient>

public data class PatientCareTeam(
    public val emergencyContacts: ImmutableList<PatientContact> = immutableListOf(),
    public val generalPractitioners: ImmutableList<CareProvider> = immutableListOf(),
    public val managingOrganization: OrganizationId? = null,
) {
    init {
        require(emergencyContacts.distinct().size == emergencyContacts.size)
        require(generalPractitioners.distinct().size == generalPractitioners.size)
    }
}

public data class PatientCareTeamChanged(
    override val aggregateId: PatientId,
    public val context: ActionContext,
) : DomainEvent<Patient>

public class Patient(
    id: PatientId = PatientId(),
    demographics: Demographics = Demographics(),
    identifiers: ImmutableList<Identifier> = immutableListOf(),
    emergencyContacts: ImmutableList<PatientContact> = immutableListOf(),
    generalPractitioners: ImmutableList<CareProvider> = immutableListOf(),
    managingOrganization: OrganizationId? = null,
    status: PatientStatus? = null,
) : AggregateRoot<Patient>(id),
    PersonRole {
    public var careTeam: PatientCareTeam =
        PatientCareTeam(emergencyContacts, generalPractitioners, managingOrganization)
        private set
    public val emergencyContacts: ImmutableList<PatientContact> get() = careTeam.emergencyContacts
    public val generalPractitioners: ImmutableList<CareProvider> get() = careTeam.generalPractitioners
    public val managingOrganization: OrganizationId? get() = careTeam.managingOrganization
    override val personDetails: PersonDetails get() = demographics.personDetails
    private var lastStatusAt: Instant? = null
    public var status: PatientStatus? = status
        private set

    public var demographics: Demographics = demographics
        private set

    public var identifiers: ImmutableList<Identifier> = identifiers
        private set

    public fun addIdentifier(identifier: Identifier) {
        check(status != PatientStatus.ENTERED_IN_ERROR)
        if (identifier in identifiers) return
        identifiers = ImmutableList(identifiers + identifier)
    }

    public fun updateDemographics(details: Demographics) {
        check(status != PatientStatus.ENTERED_IN_ERROR)
        demographics = details
    }

    public fun updateCareTeam(
        team: PatientCareTeam,
        context: ActionContext,
    ) {
        check(status == null || status == PatientStatus.ACTIVE)
        context.requireHuman()
        if (careTeam == team) return
        careTeam = team
        record(PatientCareTeamChanged(id, context))
    }

    public fun emergencyContactsOn(date: LocalDate): ImmutableList<PatientContact> =
        ImmutableList(emergencyContacts.filter { it.period?.includes(date) != false })

    internal fun applyDetails(
        details: PersonDetails,
        approval: PersonDetailsApplied<Patient>,
    ) {
        updateDemographics(demographics.withPersonDetails(details))
        record(approval)
    }

    public fun deactivate(at: Instant): PatientDeactivated {
        check(status == PatientStatus.ACTIVE || status == null)
        require(lastStatusAt?.isAfter(at) != true)
        status = PatientStatus.INACTIVE
        lastStatusAt = at
        return record(PatientDeactivated(id, at))
    }

    public fun reactivate(context: ActionContext): PatientReactivated {
        check(status == PatientStatus.INACTIVE)
        context.requireHuman()
        require(lastStatusAt?.isAfter(context.occurredAt) != true)
        status = PatientStatus.ACTIVE
        lastStatusAt = context.occurredAt
        return record(PatientReactivated(id, context))
    }
}
