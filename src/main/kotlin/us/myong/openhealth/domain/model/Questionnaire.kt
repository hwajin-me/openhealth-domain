package us.myong.openhealth.domain.model

public typealias QuestionnaireId = Id<Questionnaire>

public enum class QuestionType {
    BOOLEAN,
    DECIMAL,
    INTEGER,
    DATE,
    DATE_TIME,
    TIME,
    STRING,
    TEXT,
    URL,
    CHOICE,
    OPEN_CHOICE,
    QUANTITY,
    ATTACHMENT,
    REFERENCE,
}

public data class QuestionItem(
    public val linkId: Code,
    public val type: QuestionType,
    public val text: String,
    public val required: Boolean = false,
    public val repeats: Boolean = false,
    public val options: ImmutableList<Coding> = immutableListOf(),
) {
    init {
        require(text.isNotBlank())
        require(type == QuestionType.CHOICE || type == QuestionType.OPEN_CHOICE || options.isEmpty())
    }
}

public class Questionnaire(
    id: QuestionnaireId = QuestionnaireId(),
    public val publication: Publication,
    public val items: ImmutableList<QuestionItem>,
    public val subjectTypes: ImmutableList<Code> = immutableListOf(),
    public val purpose: String? = null,
    public val effective: ClinicalPeriod? = null,
) : AggregateRoot<Questionnaire>(id) {
    public val subjectResources: ImmutableList<R4ResourceType> = subjectTypes.resourceTypes()

    init {
        require(items.isNotEmpty())
        require(purpose == null || purpose.isNotBlank())
        require(items.distinctBy { it.linkId }.size == items.size)
    }
}
