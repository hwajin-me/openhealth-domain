package us.myong.openhealth.domain.model

/** The legacy personal scale is ordinal. An omitted score means unreported. */
public enum class SymptomSeverity(
    public val score: Int,
) {
    ONE(1),
    TWO(2),
    THREE(3),
    FOUR(4),
    FIVE(5),
    SIX(6),
    SEVEN(7),
    EIGHT(8),
    NINE(9),
    TEN(10),
    ;

    public companion object {
        public fun from(score: Int): SymptomSeverity = requireNotNull(entries.find { it.score == score })
    }
}

public data class SymptomEntry(
    public val symptom: CodeableConcept,
    public val severity: SymptomSeverity? = null,
    public val site: CodeableConcept? = null,
    public val duration: String? = null,
    public val frequency: String? = null,
    public val notes: String? = null,
) {
    public val knownSymptom: KcdSymptom? get() = symptom.knownTerms.filterIsInstance<KcdSymptom>().singleOrNull()

    init {
        require(listOfNotNull(duration, frequency, notes).none(String::isBlank))
    }
}
