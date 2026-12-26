package us.myong.openhealth.domain.model

public typealias SearchParameterId = Id<SearchParameter>

public enum class XPathUsage(
    wire: String,
) : BoundCode {
    NORMAL("normal"),
    PHONETIC("phonetic"),
    NEARBY("nearby"),
    DISTANCE("distance"),
    OTHER("other"),
    ;

    override val code: Code = Code(wire)
}

public enum class SearchModifier(
    wire: String,
) : BoundCode {
    MISSING("missing"),
    EXACT("exact"),
    CONTAINS("contains"),
    NOT("not"),
    TEXT("text"),
    IN("in"),
    NOT_IN("not-in"),
    BELOW("below"),
    ABOVE("above"),
    TYPE("type"),
    IDENTIFIER("identifier"),
    OF_TYPE("ofType"),
    ;

    override val code: Code = Code(wire)
}

public enum class SearchComparator(
    wire: String,
) : BoundCode {
    EQUAL("eq"),
    NOT_EQUAL("ne"),
    GREATER_THAN("gt"),
    LESS_THAN("lt"),
    GREATER_OR_EQUAL("ge"),
    LESS_OR_EQUAL("le"),
    STARTS_AFTER("sa"),
    ENDS_BEFORE("eb"),
    APPROXIMATE("ap"),
    ;

    override val code: Code = Code(wire)
}

public enum class SearchType { NUMBER, DATE, STRING, TOKEN, REFERENCE, COMPOSITE, QUANTITY, URI, SPECIAL }

public class SearchParameter(
    id: SearchParameterId = SearchParameterId(),
    public val publication: Publication,
    public val description: String,
    public val code: Code,
    public val bases: ImmutableList<Code>,
    public val type: SearchType,
    public val expression: String? = null,
    public val targets: ImmutableList<Code> = immutableListOf(),
    public val comparators: ImmutableList<SearchComparator> = immutableListOf(),
    public val modifiers: ImmutableList<SearchModifier> = immutableListOf(),
    public val xpathUsage: XPathUsage? = null,
    public val xpath: String? = null,
    public val chains: ImmutableList<String> = immutableListOf(),
) : AggregateRoot<SearchParameter>(id) {
    public val baseTypes: ImmutableList<R4ResourceType> = bases.resourceTypes()
    public val targetTypes: ImmutableList<R4ResourceType> = targets.resourceTypes()

    init {
        require(description.isNotBlank())
        require(bases.isNotEmpty())
        require(expression == null || expression.isNotBlank())
        require(xpath == null || (xpath.isNotBlank() && xpathUsage != null))
        require(chains.isEmpty() || type == SearchType.REFERENCE)
        require(chains.none(String::isBlank) && chains.distinct().size == chains.size)
        require(comparators.distinct().size == comparators.size && modifiers.distinct().size == modifiers.size)
    }
}
