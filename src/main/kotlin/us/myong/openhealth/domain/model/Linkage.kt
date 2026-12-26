package us.myong.openhealth.domain.model

public typealias LinkageId = Id<Linkage>

public class Linkage(
    id: LinkageId = LinkageId(),
    public val source: RecordLink<*>,
    public val alternatives: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val historical: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val author: CareProvider? = null,
    public val active: Boolean? = null,
) : AggregateRoot<Linkage>(id) {
    init {
        require(source !in alternatives && source !in historical)
        require(alternatives.isNotEmpty() || historical.isNotEmpty())
        require(alternatives.none { it in historical })
    }
}
