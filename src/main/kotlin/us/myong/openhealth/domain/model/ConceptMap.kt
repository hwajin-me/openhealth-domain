package us.myong.openhealth.domain.model

public typealias ConceptMapId = Id<ConceptMap>

public enum class Equivalence {
    RELATED_TO,
    EQUIVALENT,
    EQUAL,
    WIDER,
    SUBSUMES,
    NARROWER,
    SPECIALIZES,
    INEXACT,
    UNMATCHED,
    DISJOINT,
}

public data class ConceptMapping(
    public val source: Coding,
    public val target: Coding?,
    public val equivalence: Equivalence,
    public val comment: String? = null,
) {
    init {
        require((target == null) == (equivalence == Equivalence.UNMATCHED))
        require(source.system != null && (target == null || target.system != null))
    }
}

public class ConceptMap(
    id: ConceptMapId = ConceptMapId(),
    public val publication: Publication,
    public val mappings: ImmutableList<ConceptMapping>,
    public val source: Canonical? = null,
    public val target: Canonical? = null,
) : AggregateRoot<ConceptMap>(id) {
    init {
        require(mappings.isNotEmpty())
    }

    public fun translate(coding: Coding): List<ConceptMapping> =
        mappings.filter {
            it.source.system == coding.system &&
                it.source.code == coding.code &&
                (it.source.version == null || it.source.version == coding.version)
        }
}
