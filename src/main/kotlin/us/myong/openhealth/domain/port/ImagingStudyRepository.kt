package us.myong.openhealth.domain.port

import us.myong.openhealth.domain.model.DiagnosticReport
import us.myong.openhealth.domain.model.DicomUid
import us.myong.openhealth.domain.model.ImagingStudy
import us.myong.openhealth.domain.model.ImagingStudyId
import us.myong.openhealth.domain.model.PatientId

/** A repeated Study Instance UID must be reconciled before associating a study with a different patient. */
public interface ImagingStudyRepository : AggregateRepository<ImagingStudy> {
    public fun byStudyUid(uid: DicomUid): Versioned<ImagingStudy>?

    public fun forPatient(patientId: PatientId): List<Versioned<ImagingStudy>>

    public fun forPatient(
        patientId: PatientId,
        request: PageRequest,
    ): PageResult<Versioned<ImagingStudy>> = forPatient(patientId).page(request)
}

public interface DiagnosticReportRepository : AggregateRepository<DiagnosticReport> {
    public fun forStudy(
        patientId: PatientId,
        studyId: ImagingStudyId,
    ): List<Versioned<DiagnosticReport>>

    public fun forStudy(
        patientId: PatientId,
        studyId: ImagingStudyId,
        request: PageRequest,
    ): PageResult<Versioned<DiagnosticReport>> = forStudy(patientId, studyId).page(request)
}
