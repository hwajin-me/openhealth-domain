package us.myong.openhealth.domain.model

public typealias EvidenceId = Id<Evidence>

public class Evidence(
    id: EvidenceId = EvidenceId(),
    public val publication: Publication,
    public val exposureBackground: Canonical,
    public val comparison: Canonical? = null,
    public val outcomes: ImmutableList<Canonical> = immutableListOf(),
    public val studies: ImmutableList<ResearchStudyId> = immutableListOf(),
) : AggregateRoot<Evidence>(id)
