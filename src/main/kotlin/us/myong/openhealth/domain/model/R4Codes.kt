package us.myong.openhealth.domain.model

internal fun Code.isResourceType(): Boolean = R4ResourceType.from(this) != null

internal fun Code.isFhirVersion(): Boolean = R4Version.from(this) != null

private val mediaType = Regex("[A-Za-z0-9][A-Za-z0-9!#$&^_.+-]{0,126}/[A-Za-z0-9][A-Za-z0-9!#$&^_.+-]{0,126}")

/** Parameters are retained for the adapter. Only the type and subtype are checked here. */
internal fun Code.isMediaType(): Boolean = mediaType.matches(value.substringBefore(';').trimEnd())

internal fun Code.isCapabilityFormat(): Boolean = value in setOf("json", "xml", "ttl") || isMediaType()
