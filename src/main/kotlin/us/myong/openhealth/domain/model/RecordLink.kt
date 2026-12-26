package us.myong.openhealth.domain.model

import kotlin.reflect.KClass

/** A heterogeneous reference still pairs the record class and ID at the call site. */
public data class RecordLink<T : Any>(
    public val type: KClass<T>,
    public val id: Id<T>,
)

public data class RecordVersion(
    public val record: RecordLink<*>,
    public val version: Long,
) {
    init {
        require(version > 0)
    }

    internal fun requirePatient(patientId: PatientId) {
        if (record.type == Patient::class) require(record == RecordLink(Patient::class, patientId))
    }
}

public data class Canonical(
    public val uri: Namespace,
    public val version: String? = null,
) {
    init {
        require(version == null || version.isNotBlank())
    }
}

public enum class PublicationStatus { DRAFT, ACTIVE, RETIRED, UNKNOWN }

public data class Publication(
    public val canonical: Canonical,
    public val name: String,
    public val status: PublicationStatus,
    public val publisher: String? = null,
    public val date: ClinicalTime? = null,
    public val experimental: Boolean? = null,
) {
    init {
        require(name.isNotBlank() && (publisher == null || publisher.isNotBlank()))
    }
}

public data class Attachment(
    public val mediaType: Code,
    public val binaryId: BinaryId? = null,
    public val location: Namespace? = null,
    public val title: String? = null,
    public val created: ClinicalTime? = null,
    public val sizeBytes: Long? = null,
) {
    init {
        require(binaryId != null || location != null)
        require(mediaType.isMediaType())
        require(title == null || title.isNotBlank())
        require(sizeBytes == null || sizeBytes >= 0)
    }
}

public data class TimeWindow(
    public val start: java.time.OffsetDateTime,
    public val end: java.time.OffsetDateTime,
) {
    init {
        require(start.isBefore(end))
    }

    public fun overlaps(other: TimeWindow): Boolean = start.isBefore(other.end) && other.start.isBefore(end)

    public fun contains(other: TimeWindow): Boolean = !other.start.isBefore(start) && !other.end.isAfter(end)

    public val duration: java.time.Duration get() = java.time.Duration.between(start, end)
}
