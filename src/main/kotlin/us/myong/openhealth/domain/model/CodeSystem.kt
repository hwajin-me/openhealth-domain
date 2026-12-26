package us.myong.openhealth.domain.model

public typealias CodeSystemId = Id<CodeSystem>

public enum class HierarchyMeaning(
    wire: String,
) : BoundCode {
    GROUPED_BY("grouped-by"),
    IS_A("is-a"),
    PART_OF("part-of"),
    CLASSIFIED_WITH("classified-with"),
    ;

    override val code: Code = Code(wire)
}

public enum class CodeContent { NOT_PRESENT, EXAMPLE, FRAGMENT, COMPLETE, SUPPLEMENT }

public data class DefinedConcept(
    public val code: Code,
    public val display: String? = null,
    public val definition: String? = null,
    public val deprecated: Boolean = false,
) {
    init {
        require(display == null || display.isNotBlank())
        require(definition == null || definition.isNotBlank())
    }
}

public class CodeSystem(
    id: CodeSystemId = CodeSystemId(),
    public val publication: Publication,
    public val content: CodeContent,
    public val caseSensitive: Boolean,
    public val concepts: ImmutableList<DefinedConcept> = immutableListOf(),
    public val valueSet: Canonical? = null,
    public val supplements: Canonical? = null,
    public val hierarchyMeaning: HierarchyMeaning? = null,
) : AggregateRoot<CodeSystem>(id) {
    init {
        require((content == CodeContent.SUPPLEMENT) == (supplements != null))
        require(content != CodeContent.NOT_PRESENT || concepts.isEmpty())
        require(concepts.distinctBy { key(it.code) }.size == concepts.size)
    }

    private fun key(code: Code): String = if (caseSensitive) code.value else code.value.lowercase()

    public fun find(code: Code): DefinedConcept? = concepts.firstOrNull { key(it.code) == key(code) }
}
