package us.myong.openhealth.domain.model

import java.time.OffsetDateTime

public typealias DiagnosticReportId = Id<DiagnosticReport>

public enum class ReportStatus {
    REGISTERED,
    PARTIAL,
    PRELIMINARY,
    FINAL,
    AMENDED,
    CORRECTED,
    APPENDED,
    CANCELLED,
    ENTERED_IN_ERROR,
    UNKNOWN,
}

public data class DiagnosticReportIssued(
    public val reportId: DiagnosticReportId,
    public val patientId: PatientId,
    public val issuedAt: OffsetDateTime,
) : DomainEvent<DiagnosticReport> {
    override val aggregateId: DiagnosticReportId get() = reportId
}

public class DiagnosticReport(
    id: DiagnosticReportId = DiagnosticReportId(),
    public val patientId: PatientId,
    public val code: CodeableConcept,
    status: ReportStatus,
    public val observationIds: ImmutableList<ObservationId> = immutableListOf(),
    public val conclusion: String? = null,
    public val conclusionCodes: ImmutableList<CodeableConcept> = immutableListOf(),
    public val categories: ImmutableList<CodeableConcept> = immutableListOf(),
    public val encounterId: EncounterId? = null,
    public val basedOn: ImmutableList<ServiceRequestId> = immutableListOf(),
    public val effective: ClinicalTiming? = null,
    issuedAt: OffsetDateTime? = null,
    public val performers: ImmutableList<CareProvider> = immutableListOf(),
    public val interpreters: ImmutableList<CareProvider> = immutableListOf(),
    public val specimens: ImmutableList<SpecimenId> = immutableListOf(),
    public val imagingStudyIds: ImmutableList<ImagingStudyId> = immutableListOf(),
    public val media: ImmutableList<ReportMedia> = immutableListOf(),
    public val presentedForms: ImmutableList<Attachment> = immutableListOf(),
    public val imagingFindings: ImmutableList<RadiologyFinding> = immutableListOf(),
) : AggregateRoot<DiagnosticReport>(id) {
    private val hasContent: Boolean
        get() =
            observationIds.isNotEmpty() ||
                conclusion != null ||
                conclusionCodes.isNotEmpty() ||
                media.isNotEmpty() ||
                presentedForms.isNotEmpty() ||
                imagingFindings.isNotEmpty()

    init {
        require(conclusion == null || conclusion.isNotBlank())
        require(observationIds.distinct().size == observationIds.size)
        require(imagingStudyIds.distinct().size == imagingStudyIds.size)
        require(imagingFindings.distinct().size == imagingFindings.size)
        require(imagingFindings.all { item -> item.frames.all { it.studyId in imagingStudyIds } })
        require(media.distinct().size == media.size)
        if (status in setOf(ReportStatus.FINAL, ReportStatus.AMENDED, ReportStatus.CORRECTED, ReportStatus.APPENDED)) {
            require(hasContent) { "A released report requires content" }
        }
    }

    public var status: ReportStatus = status
        private set

    public var issuedAt: OffsetDateTime? = issuedAt
        private set

    internal fun issue(at: OffsetDateTime): DiagnosticReportIssued {
        check(status == ReportStatus.PRELIMINARY || status == ReportStatus.PARTIAL || status == ReportStatus.REGISTERED)
        check(hasContent)
        require(issuedAt?.isAfter(at) != true)
        issuedAt = at
        status = ReportStatus.FINAL
        return record(DiagnosticReportIssued(id, patientId, at))
    }
}
