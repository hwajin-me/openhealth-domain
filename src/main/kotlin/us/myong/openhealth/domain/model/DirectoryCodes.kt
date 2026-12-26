package us.myong.openhealth.domain.model

/** Recognized codes assist local workflows. Other codings remain on the original CodeableConcept. */
public interface DirectoryCode {
    public val system: Namespace
    public val code: Code

    public fun concept(): CodeableConcept = CodeableConcept(immutableListOf(Coding(code, system)))

    public fun matches(term: CodeableConcept): Boolean = term.contains(system, code)
}

public enum class PractitionerRoleCode(
    wire: String,
) : DirectoryCode {
    DOCTOR("doctor"),
    NURSE("nurse"),
    PHARMACIST("pharmacist"),
    RESEARCHER("researcher"),
    TEACHER("teacher"),
    ICT("ict"),
    ;

    override val system: Namespace = Namespace("http://terminology.hl7.org/CodeSystem/practitioner-role")
    override val code: Code = Code(wire)
}

public enum class OrganizationType(
    wire: String,
) : DirectoryCode {
    HEALTHCARE_PROVIDER("prov"),
    DEPARTMENT("dept"),
    TEAM("team"),
    GOVERNMENT("govt"),
    INSURANCE("ins"),
    PAYER("pay"),
    EDUCATION("edu"),
    RELIGIOUS("reli"),
    RESEARCH_SPONSOR("crs"),
    COMMUNITY_GROUP("cg"),
    BUSINESS("bus"),
    OTHER("other"),
    ;

    override val system: Namespace = Namespace("http://terminology.hl7.org/CodeSystem/organization-type")
    override val code: Code = Code(wire)
}

public enum class AffiliationRole(
    wire: String,
) : DirectoryCode {
    PROVIDER("provider"),
    AGENCY("agency"),
    RESEARCH("research"),
    PAYER("payer"),
    DIAGNOSTICS("diagnostics"),
    SUPPLIER("supplier"),
    INFORMATION_EXCHANGE("HIE/HIO"),
    MEMBER("member"),
    ;

    override val system: Namespace = Namespace("http://hl7.org/fhir/organization-role")
    override val code: Code = Code(wire)
}

public enum class LocationPhysicalType(
    wire: String,
) : DirectoryCode {
    SITE("si"),
    BUILDING("bu"),
    WING("wi"),
    WARD("wa"),
    LEVEL("lvl"),
    CORRIDOR("co"),
    ROOM("ro"),
    BED("bd"),
    VEHICLE("ve"),
    HOUSE("ho"),
    CABINET("ca"),
    ROAD("rd"),
    AREA("area"),
    JURISDICTION("jdn"),
    ;

    override val system: Namespace = Namespace("http://terminology.hl7.org/CodeSystem/location-physical-type")
    override val code: Code = Code(wire)
}
