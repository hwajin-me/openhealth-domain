package us.myong.openhealth.domain.model

import java.net.URI
import java.util.UUID

/** Local identity. The type parameter prevents references to a different kind of record. */
@JvmInline
public value class Id<T>(
    public val value: String,
) {
    /** New local keys are UUIDs. Explicit string keys preserve existing database identities. */
    public constructor(uuid: UUID = UUID.randomUUID()) : this(uuid.toString())

    public val uuid: UUID? get() = value.canonicalUuid()

    init {
        require(value.isNotBlank() && value == value.trim()) { "Invalid record ID" }
    }

    override fun toString(): String = value
}

/** Project only keys that can be written back without changing even one character of an existing ID. */
internal fun String.canonicalUuid(): UUID? {
    if (length != 36) return null
    return runCatching { UUID.fromString(this) }.getOrNull()?.takeIf { it.toString() == this }
}

/** A business identifier is meaningful within its issuing namespace, independently of a local record ID. */
public data class Identifier(
    public val value: String,
    public val system: Namespace? = null,
    public val use: IdentifierUse? = null,
    public val type: CodeableConcept? = null,
    public val period: ClinicalPeriod? = null,
    public val assigner: OrganizationId? = null,
) {
    init {
        require(value.isNotBlank())
    }
}

public enum class IdentifierUse { USUAL, OFFICIAL, TEMPORARY, SECONDARY, OLD }

@JvmInline
public value class Namespace(
    public val value: String,
) {
    init {
        require(URI.create(value).isAbsolute) { "An absolute namespace URI is required" }
    }
}
