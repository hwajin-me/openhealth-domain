package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.LocalTime

public typealias QuestionnaireResponseId = Id<QuestionnaireResponse>

public enum class ResponseStatus { IN_PROGRESS, COMPLETED, AMENDED, ENTERED_IN_ERROR, STOPPED }

public data class QuestionAnswer(
    public val linkId: Code,
    public val value: AnswerValue,
)

public sealed interface AnswerValue {
    public data class Text(
        public val text: String,
    ) : AnswerValue {
        init {
            require(text.isNotBlank())
        }
    }

    public data class Flag(
        public val value: Boolean,
    ) : AnswerValue

    public data class Decimal(
        public val number: BigDecimal,
    ) : AnswerValue

    public data class Integer(
        public val number: Int,
    ) : AnswerValue

    public data class Date(
        public val date: ClinicalDate,
    ) : AnswerValue

    public data class DateTime(
        public val time: ClinicalTime,
    ) : AnswerValue

    public data class Time(
        public val time: LocalTime,
    ) : AnswerValue

    public data class Url(
        public val url: Namespace,
    ) : AnswerValue

    public data class Choice(
        public val coding: Coding,
    ) : AnswerValue

    public data class Amount(
        public val quantity: Quantity,
    ) : AnswerValue

    public data class File(
        public val file: Attachment,
    ) : AnswerValue

    public data class Reference(
        public val link: RecordLink<*>,
    ) : AnswerValue

    public fun matches(question: QuestionItem): Boolean =
        when (this) {
            is Text -> question.type in setOf(QuestionType.STRING, QuestionType.TEXT, QuestionType.OPEN_CHOICE)
            is Flag -> question.type == QuestionType.BOOLEAN
            is Decimal -> question.type == QuestionType.DECIMAL
            is Integer -> question.type == QuestionType.INTEGER
            is Date -> question.type == QuestionType.DATE
            is DateTime -> question.type == QuestionType.DATE_TIME
            is Time -> question.type == QuestionType.TIME
            is Url -> question.type == QuestionType.URL
            is Choice ->
                question.type in setOf(QuestionType.CHOICE, QuestionType.OPEN_CHOICE) &&
                    (
                        question.options.isEmpty() ||
                            question.options.any {
                                it.code == coding.code &&
                                    it.system == coding.system &&
                                    (it.version == null || it.version == coding.version)
                            }
                    )
            is Amount -> question.type == QuestionType.QUANTITY
            is File -> question.type == QuestionType.ATTACHMENT
            is Reference -> question.type == QuestionType.REFERENCE
        }
}

public class QuestionnaireResponse(
    id: QuestionnaireResponseId = QuestionnaireResponseId(),
    public val questionnaire: Canonical,
    status: ResponseStatus,
    public val patientId: PatientId,
    public val author: RecordLink<*>? = null,
    public val authored: ClinicalTime? = null,
    public val encounterId: EncounterId? = null,
    answers: ImmutableList<QuestionAnswer> = immutableListOf(),
) : AggregateRoot<QuestionnaireResponse>(id) {
    public var status: ResponseStatus = status
        private set

    public var answers: ImmutableList<QuestionAnswer> = answers
        private set

    public fun submit(
        form: Questionnaire,
        responses: ImmutableList<QuestionAnswer>,
    ) {
        check(status == ResponseStatus.IN_PROGRESS)
        require(questionnaire == form.publication.canonical)
        val items = form.items.associateBy { it.linkId }
        val groups = responses.groupBy { it.linkId }
        require(groups.keys.all { it in items })
        for (item in items.values) {
            val values = groups[item.linkId].orEmpty()
            require(!item.required || values.isNotEmpty())
            require(item.repeats || values.size <= 1)
            require(values.all { it.value.matches(item) })
        }
        answers = responses
        status = ResponseStatus.COMPLETED
    }
}
