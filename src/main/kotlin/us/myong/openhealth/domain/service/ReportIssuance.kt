package us.myong.openhealth.domain.service

import us.myong.openhealth.domain.model.BodyLaterality
import us.myong.openhealth.domain.model.ClinicalPeriod
import us.myong.openhealth.domain.model.ClinicalTime
import us.myong.openhealth.domain.model.ClinicalTiming
import us.myong.openhealth.domain.model.DiagnosticReport
import us.myong.openhealth.domain.model.DiagnosticReportIssued
import us.myong.openhealth.domain.model.DicomUid
import us.myong.openhealth.domain.model.EventStatus
import us.myong.openhealth.domain.model.ImagingStudy
import us.myong.openhealth.domain.model.ImagingStudyStatus
import us.myong.openhealth.domain.model.Media
import us.myong.openhealth.domain.model.Observation
import us.myong.openhealth.domain.model.ObservationId
import us.myong.openhealth.domain.model.ObservationStatus
import us.myong.openhealth.domain.model.precedes
import java.time.OffsetDateTime

/** Issue a new report with all direct results and panel members supplied once, in any order. */
public object ReportIssuance {
    public fun issue(
        report: DiagnosticReport,
        findings: Collection<Observation>,
        at: OffsetDateTime,
        studies: Collection<ImagingStudy> = emptyList(),
        media: Collection<Media> = emptyList(),
    ): DiagnosticReportIssued {
        val byId = findings.associateBy { it.id }
        require(byId.size == findings.size) { "Duplicate observations" }
        verifyPanels(report.observationIds, byId)
        verifyImages(report, studies, media, at)
        for (finding in byId.values) {
            require(finding.patientId == report.patientId) { "Observation belongs to another patient" }
            require(finding.issuedAt?.isAfter(at) != true) { "Observation was issued after the report" }
            require(finding.hasFindings) { "An observation has no result, absent reason or panel members" }
            require(
                finding.status == ObservationStatus.FINAL ||
                    finding.status == ObservationStatus.AMENDED ||
                    finding.status == ObservationStatus.CORRECTED,
            ) { "An observation is not final" }
        }
        return report.issue(at)
    }

    private fun verifyImages(
        report: DiagnosticReport,
        studies: Collection<ImagingStudy>,
        media: Collection<Media>,
        at: OffsetDateTime,
    ) {
        val exams = studies.associateBy { it.id }
        val images = media.associateBy { it.id }
        require(exams.size == studies.size && exams.keys == report.imagingStudyIds.toSet())
        require(images.size == media.size && images.keys == report.media.map { it.mediaId }.toSet())
        require(exams.values.all { it.patientId == report.patientId && it.status == ImagingStudyStatus.AVAILABLE })
        val issued = ClinicalTime.At(at)
        for (form in report.presentedForms) form.created?.requireAvailableBy(issued)
        val used = mutableSetOf<DicomUid>()
        for (study in studies) {
            require(study.instanceUids().all(used::add)) { "Repeated DICOM UID across studies" }
            require(study.started?.isAfter(at) != true)
            require(study.series.none { it.started?.isAfter(at) == true })
        }
        for (finding in report.imagingFindings) {
            for (frame in finding.frames) {
                val study = exams.getValue(frame.studyId)
                val group = requireNotNull(study.resolveSeries(frame)) { "Finding refers to an unresolved frame" }
                val side = group.side
                if (side != null && side != BodyLaterality.BILATERAL) {
                    require(finding.side == null || finding.side == side)
                }
            }
        }
        for (selection in report.media) {
            val image = images.getValue(selection.mediaId)
            require(image.patientId == report.patientId && image.status == EventStatus.COMPLETED)
            image.created?.requireAvailableBy(issued)
            image.content.created?.requireAvailableBy(issued)
            image.sourceFrame?.let { frame ->
                require(exams[frame.studyId]?.contains(frame) == true) { "Unresolved DICOM frame" }
            }
            selection.segment?.let { require(it.end <= requireNotNull(image.duration)) }
        }
    }

    /** Keep uncertain dates. A known acquisition bound after issuance makes the evidence unavailable. */
    private fun ClinicalTiming.requireAvailableBy(issued: ClinicalTime.At) {
        val future =
            when (this) {
                is ClinicalTime -> issued.precedes(this)
                is ClinicalPeriod -> start?.let(issued::precedes) == true || end?.let(issued::precedes) == true
            }
        require(!future) { "Report evidence was created after issuance" }
    }

    private fun verifyPanels(
        roots: List<ObservationId>,
        byId: Map<ObservationId, Observation>,
    ) {
        val verified = mutableSetOf<ObservationId>()
        val visiting = mutableSetOf<ObservationId>()
        val visit =
            DeepRecursiveFunction<ObservationId, Unit> { id ->
                if (id !in verified) {
                    require(visiting.add(id)) { "Cyclic observation panel" }
                    val finding = requireNotNull(byId[id]) { "Missing observation" }
                    for (member in finding.members) callRecursive(member)
                    visiting.remove(id)
                    verified.add(id)
                }
            }
        for (root in roots) visit(root)
        require(verified.size == byId.size) { "Unrelated observations supplied" }
    }
}
