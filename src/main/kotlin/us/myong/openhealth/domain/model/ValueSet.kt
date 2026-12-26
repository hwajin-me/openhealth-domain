package us.myong.openhealth.domain.model

public typealias ValueSetId = Id<ValueSet>

public data class CodeSelection(
    public val system: Namespace,
    public val version: String? = null,
    public val codes: ImmutableList<Code> = immutableListOf(),
) {
    init {
        require(version == null || version.isNotBlank())
        require(codes.distinct().size == codes.size)
    }

    internal fun matches(coding: Coding): Boolean =
        system == coding.system &&
            (version == null || version == coding.version) &&
            (codes.isEmpty() || coding.code in codes)
}

public class ValueSet(
    id: ValueSetId = ValueSetId(),
    public val publication: Publication,
    public val includes: ImmutableList<CodeSelection>,
    public val excludes: ImmutableList<CodeSelection> = immutableListOf(),
    public val immutable: Boolean? = null,
) : AggregateRoot<ValueSet>(id) {
    init {
        require(includes.isNotEmpty())
    }

    public fun contains(coding: Coding): Boolean =
        includes.any { it.matches(coding) } && excludes.none { it.matches(coding) }
}
