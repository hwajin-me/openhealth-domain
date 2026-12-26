package us.myong.openhealth.domain.model

public typealias ResearchStudyId = Id<ResearchStudy>

public enum class StudyStatus {
    ACTIVE,
    ADMINISTRATIVELY_COMPLETED,
    APPROVED,
    CLOSED_TO_ACCRUAL,
    CLOSED_TO_ACCRUAL_AND_INTERVENTION,
    COMPLETED,
    DISAPPROVED,
    IN_REVIEW,
    TEMPORARILY_CLOSED_TO_ACCRUAL,
    TEMPORARILY_CLOSED_TO_ACCRUAL_AND_INTERVENTION,
    WITHDRAWN,
}

public class ResearchStudy(
    id: ResearchStudyId = ResearchStudyId(),
    public val status: StudyStatus,
    public val title: String,
    public val sponsor: OrganizationId? = null,
    public val investigator: CareProvider? = null,
    public val period: ClinicalPeriod? = null,
    public val conditions: ImmutableList<CodeableConcept> = immutableListOf(),
    public val sites: ImmutableList<LocationId> = immutableListOf(),
    public val protocols: ImmutableList<Canonical> = immutableListOf(),
    public val arms: ImmutableList<Code> = immutableListOf(),
) : AggregateRoot<ResearchStudy>(id) {
    init {
        require(title.isNotBlank())
    }
}
