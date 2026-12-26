package us.myong.openhealth.domain.model

@JvmInline
public value class Code(
    public val value: String,
) {
    init {
        require(value.isNotBlank() && value == value.trim() && "  " !in value)
        require(value.none { it.isWhitespace() && it != ' ' })
    }
}

public data class Coding(
    public val code: Code,
    public val system: Namespace? = null,
    public val version: String? = null,
    public val display: String? = null,
    public val userSelected: Boolean? = null,
) {
    public val medicalSystem: MedicalCodeSystem? get() = system?.let(MedicalCodeSystem::from)
    public val knownTerm: MedicalTerm? get() = MedicalTerm.from(this)

    init {
        require(version == null || version.isNotBlank())
        require(display == null || display.isNotBlank())
    }
}

/** Original text can stand alone or accompany translations in several coding systems. */
public data class CodeableConcept(
    public val codings: ImmutableList<Coding> = immutableListOf(),
    public val text: String? = null,
) {
    public val knownTerms: ImmutableList<MedicalTerm> get() =
        ImmutableList(
            codings.mapNotNull { it.knownTerm }.distinct(),
        )

    public fun contains(term: MedicalTerm): Boolean = codings.any(term::matches)

    init {
        require(text == null || text.isNotBlank())
        require(codings.isNotEmpty() || text != null) { "A coding or original text is required" }
    }

    public fun contains(
        system: Namespace,
        code: Code,
    ): Boolean = codings.any { it.system == system && it.code == code }
}
