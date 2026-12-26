package us.myong.openhealth.domain.port

import us.myong.openhealth.domain.model.Namespace
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.Person
import us.myong.openhealth.domain.model.Practitioner
import us.myong.openhealth.domain.model.PractitionerId
import us.myong.openhealth.domain.model.PractitionerRole
import us.myong.openhealth.domain.model.RecordLink
import us.myong.openhealth.domain.model.RelatedPerson
import java.time.LocalDate

/** Return every candidate. An identifier match never authorizes a merge or a profile update. */
public interface PersonDirectory : AggregateRepository<Person> {
    public fun byIdentifier(
        system: Namespace,
        value: String,
    ): List<Versioned<Person>>

    public fun linkedTo(role: RecordLink<*>): List<Versioned<Person>>
}

public interface RelatedPersonRepository : AggregateRepository<RelatedPerson> {
    public fun forPatient(
        patientId: PatientId,
        on: LocalDate,
    ): List<Versioned<RelatedPerson>>
}

public interface PractitionerRepository : AggregateRepository<Practitioner> {
    public fun byIdentifier(
        system: Namespace,
        value: String,
    ): List<Versioned<Practitioner>>
}

public interface PractitionerRoleRepository : AggregateRepository<PractitionerRole> {
    public fun forPractitioner(
        practitionerId: PractitionerId,
        on: LocalDate,
    ): List<Versioned<PractitionerRole>>
}
