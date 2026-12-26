package us.myong.openhealth.domain.model

/** Closed R4 bindings. Example and preferred terminology remains open to other coding systems. */
public interface BoundCode {
    public val code: Code
}

internal fun <T : BoundCode> Code.requireBinding(values: List<T>): T =
    requireNotNull(values.firstOrNull { it.code == this }) { "Unknown code in required binding" }

internal fun <T : BoundCode> CodeableConcept.requireBinding(
    system: Namespace,
    values: List<T>,
): T {
    val codes = codings.filter { it.system == system }.map { it.code }.distinct()
    return requireNotNull(codes.singleOrNull()) { "Expected one code in the bound system" }.requireBinding(values)
}

internal fun List<Code>.resourceTypes(): ImmutableList<R4ResourceType> =
    ImmutableList(map { requireNotNull(R4ResourceType.from(it)) })

public enum class R4Version(
    wire: String,
) : BoundCode {
    V0_01("0.01"),
    V0_05("0.05"),
    V0_06("0.06"),
    V0_11("0.11"),
    V0_0_80("0.0.80"),
    V0_0_81("0.0.81"),
    V0_0_82("0.0.82"),
    V0_4_0("0.4.0"),
    V0_5_0("0.5.0"),
    V1_0_0("1.0.0"),
    V1_0_1("1.0.1"),
    V1_0_2("1.0.2"),
    V1_1_0("1.1.0"),
    V1_4_0("1.4.0"),
    V1_6_0("1.6.0"),
    V1_8_0("1.8.0"),
    V3_0_0("3.0.0"),
    V3_0_1("3.0.1"),
    V3_3_0("3.3.0"),
    V3_5_0("3.5.0"),
    V4_0_0("4.0.0"),
    V4_0_1("4.0.1"),
    ;

    override val code: Code = Code(wire)

    public companion object {
        private val byCode = entries.associateBy { it.code }

        public fun from(code: Code): R4Version? = byCode[code]
    }
}

public enum class RequestResourceType(
    wire: String,
) : BoundCode {
    APPOINTMENT("Appointment"),
    APPOINTMENT_RESPONSE("AppointmentResponse"),
    CARE_PLAN("CarePlan"),
    CLAIM("Claim"),
    COMMUNICATION_REQUEST("CommunicationRequest"),
    CONTRACT("Contract"),
    DEVICE_REQUEST("DeviceRequest"),
    ENROLLMENT_REQUEST("EnrollmentRequest"),
    IMMUNIZATION_RECOMMENDATION("ImmunizationRecommendation"),
    MEDICATION_REQUEST("MedicationRequest"),
    NUTRITION_ORDER("NutritionOrder"),
    SERVICE_REQUEST("ServiceRequest"),
    SUPPLY_REQUEST("SupplyRequest"),
    TASK("Task"),
    VISION_PRESCRIPTION("VisionPrescription"),
    ;

    override val code: Code = Code(wire)
}

public enum class CompartmentType(
    wire: String,
) : BoundCode {
    PATIENT("Patient"),
    ENCOUNTER("Encounter"),
    RELATED_PERSON("RelatedPerson"),
    PRACTITIONER("Practitioner"),
    DEVICE("Device"),
    ;

    override val code: Code = Code(wire)
}

public enum class TriggerType(
    wire: String,
) : BoundCode {
    NAMED_EVENT("named-event"),
    PERIODIC("periodic"),
    DATA_CHANGED("data-changed"),
    DATA_ADDED("data-added"),
    DATA_MODIFIED("data-modified"),
    DATA_REMOVED("data-removed"),
    DATA_ACCESSED("data-accessed"),
    DATA_ACCESS_ENDED("data-access-ended"),
    ;

    override val code: Code = Code(wire)
}

public enum class IssueType(
    wire: String,
) : BoundCode {
    INVALID("invalid"),
    STRUCTURE("structure"),
    REQUIRED("required"),
    VALUE("value"),
    INVARIANT("invariant"),
    SECURITY("security"),
    LOGIN("login"),
    UNKNOWN("unknown"),
    EXPIRED("expired"),
    FORBIDDEN("forbidden"),
    SUPPRESSED("suppressed"),
    PROCESSING("processing"),
    NOT_SUPPORTED("not-supported"),
    DUPLICATE("duplicate"),
    MULTIPLE_MATCHES("multiple-matches"),
    NOT_FOUND("not-found"),
    DELETED("deleted"),
    TOO_LONG("too-long"),
    CODE_INVALID("code-invalid"),
    EXTENSION("extension"),
    TOO_COSTLY("too-costly"),
    BUSINESS_RULE("business-rule"),
    CONFLICT("conflict"),
    TRANSIENT("transient"),
    LOCK_ERROR("lock-error"),
    NO_STORE("no-store"),
    EXCEPTION("exception"),
    TIMEOUT("timeout"),
    INCOMPLETE("incomplete"),
    THROTTLED("throttled"),
    INFORMATIONAL("informational"),
    ;

    override val code: Code = Code(wire)
}

public enum class MessageCategory(
    wire: String,
) : BoundCode {
    CONSEQUENCE("consequence"),
    CURRENCY("currency"),
    NOTIFICATION("notification"),
    ;

    override val code: Code = Code(wire)
}

public enum class EvidenceVariableType(
    wire: String,
) : BoundCode {
    DICHOTOMOUS("dichotomous"),
    CONTINUOUS("continuous"),
    DESCRIPTIVE("descriptive"),
    ;

    override val code: Code = Code(wire)
}

public enum class LocationMode(
    wire: String,
) : BoundCode {
    INSTANCE("instance"),
    KIND("kind"),
    ;

    override val code: Code = Code(wire)
}

public enum class OperationParameterUse(
    wire: String,
) : BoundCode {
    IN("in"),
    OUT("out"),
    ;

    override val code: Code = Code(wire)
}

public enum class ParticipantRequirement(
    wire: String,
) : BoundCode {
    REQUIRED("required"),
    OPTIONAL("optional"),
    INFORMATION_ONLY("information-only"),
    ;

    override val code: Code = Code(wire)
}

public enum class AdverseEventSeverity(
    wire: String,
) : BoundCode {
    MILD("mild"),
    MODERATE("moderate"),
    SEVERE("severe"),
    ;

    override val code: Code = Code(wire)

    public fun concept(): CodeableConcept = CodeableConcept(immutableListOf(Coding(code, system)))

    public companion object {
        public val system: Namespace = Namespace("http://terminology.hl7.org/CodeSystem/adverse-event-severity")
    }
}

public enum class AdverseEventOutcome(
    wire: String,
) : BoundCode {
    RESOLVED("resolved"),
    RECOVERING("recovering"),
    ONGOING("ongoing"),
    RESOLVED_WITH_SEQUELAE("resolvedWithSequelae"),
    FATAL("fatal"),
    UNKNOWN("unknown"),
    ;

    override val code: Code = Code(wire)

    public fun concept(): CodeableConcept = CodeableConcept(immutableListOf(Coding(code, system)))

    public companion object {
        public val system: Namespace = Namespace("http://terminology.hl7.org/CodeSystem/adverse-event-outcome")
    }
}

public enum class SupplyItemType(
    wire: String,
) : BoundCode {
    MEDICATION("medication"),
    DEVICE("device"),
    ;

    override val code: Code = Code(wire)

    public fun concept(): CodeableConcept = CodeableConcept(immutableListOf(Coding(code, system)))

    public companion object {
        public val system: Namespace = Namespace("http://terminology.hl7.org/CodeSystem/supply-item-type")
    }
}

public enum class ImprovementNotation(
    wire: String,
) : BoundCode {
    INCREASE("increase"),
    DECREASE("decrease"),
    ;

    override val code: Code = Code(wire)

    public fun concept(): CodeableConcept = CodeableConcept(immutableListOf(Coding(code, system)))

    public companion object {
        public val system: Namespace = Namespace("http://terminology.hl7.org/CodeSystem/measure-improvement-notation")
    }
}
