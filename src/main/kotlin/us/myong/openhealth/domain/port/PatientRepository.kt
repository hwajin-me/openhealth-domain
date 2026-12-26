package us.myong.openhealth.domain.port

import us.myong.openhealth.domain.model.Identifier
import us.myong.openhealth.domain.model.Patient
import us.myong.openhealth.domain.model.PatientId

/** Identifier lookup may return multiple candidates. Matching does not merge patients. */
public interface PatientRepository {
    public fun findById(id: PatientId): Patient?

    public fun findByIdentifier(identifier: Identifier): List<Patient>

    public fun save(patient: Patient)
}
