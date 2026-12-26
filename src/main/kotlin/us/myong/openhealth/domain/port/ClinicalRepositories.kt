package us.myong.openhealth.domain.port

import us.myong.openhealth.domain.model.AuditEvent
import us.myong.openhealth.domain.model.Consent
import us.myong.openhealth.domain.model.Encounter
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.RecordHistory
import us.myong.openhealth.domain.model.RecordLink
import us.myong.openhealth.domain.model.RecordRevision
import java.time.Instant

public interface EncounterRepository : AggregateRepository<Encounter> {
    public fun forPatient(patientId: PatientId): List<Versioned<Encounter>>
}

public interface ConsentRepository : AggregateRepository<Consent> {
    public fun activeFor(
        patientId: PatientId,
        at: Instant,
    ): List<Consent>
}

public interface RecordHistoryRepository {
    public fun find(
        patientId: PatientId,
        record: RecordLink<*>,
    ): RecordHistory?

    public fun append(
        revision: RecordRevision,
        expectedVersion: Long,
    )
}

public fun interface AccessAudit {
    public fun append(event: AuditEvent)
}
