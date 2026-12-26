package us.myong.openhealth.domain.model

import java.time.Instant

public typealias AIAnalysisArtifactId = Id<AIAnalysisArtifact>

/** Content is stored externally. Evidence retains the record version used by the analysis. */
public class AIAnalysisArtifact(
    id: AIAnalysisArtifactId = AIAnalysisArtifactId(),
    public val patientId: PatientId,
    public val jobId: AIAnalysisJobId,
    public val model: AIModel,
    public val createdAt: Instant,
    public val content: Identifier,
    public val evidence: ImmutableList<AnalysisEvidence>,
    public val attempt: AIAnalysisAttempt = AIAnalysisAttempt(jobId),
    public val imagingOutput: ImagingOutput? = null,
) : AggregateRoot<AIAnalysisArtifact>(id) {
    init {
        require(attempt.jobId == jobId)
        evidence.requireEvidenceFor(patientId)
        if (imagingOutput != null) {
            val study = RecordLink(ImagingStudy::class, imagingOutput.studyId)
            require(evidence.any { it.source.record == study })
        }
    }
}

/** Image sources can only be selected from a checked study or media snapshot. */
@ConsistentCopyVisibility
public data class AnalysisEvidence private constructor(
    public val patientId: PatientId,
    public val source: RecordVersion,
    public val frame: ImagingFrame?,
    public val segment: MediaSegment?,
) {
    public constructor(patientId: PatientId, source: RecordVersion) : this(patientId, source, null, null) {
        require(source.record.type != ImagingStudy::class && source.record.type != Media::class) {
            "Use the evidence factory for the source study or media"
        }
    }

    init {
        source.requirePatient(patientId)
        if (frame != null) require(source.record == RecordLink(ImagingStudy::class, frame.studyId))
        if (segment != null) require(source.record.type == Media::class)
    }

    public companion object {
        public fun fromStudy(
            study: ImagingStudy,
            version: Long,
        ): AnalysisEvidence {
            require(study.status == ImagingStudyStatus.AVAILABLE)
            return AnalysisEvidence(study.patientId, RecordVersion(study.reference(), version), null, null)
        }

        public fun fromFrame(
            study: ImagingStudy,
            version: Long,
            frame: ImagingFrame,
        ): AnalysisEvidence {
            require(study.contains(frame))
            return fromStudy(study, version).copy(frame = frame)
        }

        public fun fromMedia(
            media: Media,
            version: Long,
            study: ImagingStudy? = null,
        ): AnalysisEvidence {
            val patient = requireNotNull(media.patientId)
            require(media.status == EventStatus.COMPLETED)
            if (media.sourceFrame == null) {
                require(study == null)
            } else {
                requireNotNull(study)
                require(study.patientId == patient && study.status == ImagingStudyStatus.AVAILABLE)
                require(study.contains(media.sourceFrame))
            }
            return AnalysisEvidence(patient, RecordVersion(media.reference(), version), null, null)
        }

        public fun fromSegment(
            media: Media,
            version: Long,
            segment: MediaSegment,
            study: ImagingStudy? = null,
        ): AnalysisEvidence {
            require(segment.end <= requireNotNull(media.duration))
            return fromMedia(media, version, study).copy(segment = segment)
        }
    }
}

internal fun List<AnalysisEvidence>.requireEvidenceFor(patientId: PatientId) {
    require(isNotEmpty() && all { it.patientId == patientId })
    require(distinct().size == size)
    require(map { it.source }.distinct().size == distinctBy { it.source.record }.size) {
        "Conflicting versions of a source record"
    }
}
