package us.myong.openhealth.domain.model

/** A missing catalog or unrecognized version cannot establish that a code is invalid. */
public enum class TermValidation {
    VALID,
    INACTIVE,
    OUTSIDE_VALUE_SET,
    UNKNOWN_CODE,
    UNKNOWN_SYSTEM,
    UNKNOWN_VERSION,
    UNAVAILABLE,
}
