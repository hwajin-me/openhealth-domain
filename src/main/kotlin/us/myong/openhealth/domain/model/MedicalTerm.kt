package us.myong.openhealth.domain.model

/** A known concept is identified by both vocabulary and exact code, never by display text. */
public sealed interface MedicalTerm : BoundCode {
    public val system: MedicalCodeSystem
    public val display: String

    public fun coding(version: String? = null): Coding =
        system.coding(code, version, display.takeUnless { it == code.value })

    public fun concept(): CodeableConcept = CodeableConcept(immutableListOf(coding()))

    public fun matches(coding: Coding): Boolean = system.namespace == coding.system && code == coding.code

    public companion object {
        private val index: Map<MedicalCodeSystem, Map<Code, MedicalTerm>> by lazy {
            medicalCatalogs.flatten().groupBy { it.system }.mapValues { (_, terms) ->
                terms.associateBy { it.code }.also { check(it.size == terms.size) }
            }
        }

        /** Recognizes an ID only. Version-specific membership and validity require the issuing terminology. */
        public fun from(coding: Coding): MedicalTerm? = index[coding.medicalSystem]?.get(coding.code)
    }
}
