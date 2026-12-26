package us.myong.openhealth.domain.model

public typealias ImplementationGuideId = Id<ImplementationGuide>

public class ImplementationGuide(
    id: ImplementationGuideId = ImplementationGuideId(),
    public val publication: Publication,
    public val packageId: Code,
    public val versions: ImmutableList<Code>,
    public val dependencies: ImmutableList<Canonical> = immutableListOf(),
    public val profiles: ImmutableList<Canonical> = immutableListOf(),
    public val license: R4License? = null,
) : AggregateRoot<ImplementationGuide>(id) {
    public val releases: ImmutableList<R4Version> = ImmutableList(versions.map { requireNotNull(R4Version.from(it)) })

    init {
        require(versions.isNotEmpty())
        require(publication.canonical !in dependencies)
    }
}
