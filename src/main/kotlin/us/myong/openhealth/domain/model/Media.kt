package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.Duration

public typealias MediaId = Id<Media>

public data class MediaSegment(
    public val start: Duration,
    public val end: Duration,
) {
    init {
        require(!start.isNegative && end > start)
    }
}

/** Coordinates are fractions of the original width and height, independent of displayed zoom. */
public data class ImageAnnotation(
    public val x: BigDecimal,
    public val y: BigDecimal,
    public val label: String,
) {
    init {
        require(x in BigDecimal.ZERO..BigDecimal.ONE && y in BigDecimal.ZERO..BigDecimal.ONE)
        require(label.isNotBlank())
    }
}

public data class ReportMedia(
    public val mediaId: MediaId,
    public val comment: String? = null,
    public val segment: MediaSegment? = null,
    public val annotation: ImageAnnotation? = null,
) {
    init {
        require(comment == null || comment.isNotBlank())
    }
}

public enum class EventStatus {
    PREPARATION,
    IN_PROGRESS,
    NOT_DONE,
    ON_HOLD,
    STOPPED,
    COMPLETED,
    ENTERED_IN_ERROR,
    UNKNOWN,
}

public class Media(
    id: MediaId = MediaId(),
    public val status: EventStatus,
    public val content: Attachment,
    public val patientId: PatientId? = null,
    public val encounterId: EncounterId? = null,
    public val created: ClinicalTiming? = null,
    public val operator: CareProvider? = null,
    public val deviceId: DeviceId? = null,
    public val bodySite: CodeableConcept? = null,
    public val width: Int? = null,
    public val height: Int? = null,
    public val duration: Duration? = null,
    public val type: CodeableConcept? = null,
    public val modality: CodeableConcept? = null,
    public val view: CodeableConcept? = null,
    public val frames: Int? = null,
    public val sourceFrame: ImagingFrame? = null,
    public val original: MediaId? = null,
) : AggregateRoot<Media>(id) {
    init {
        require(width == null || width > 0)
        require(height == null || height > 0)
        require(duration == null || !duration.isNegative)
        require(frames == null || frames > 0)
        require(original != id)
    }
}
