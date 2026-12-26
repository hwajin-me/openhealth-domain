package us.myong.openhealth.domain.model

public typealias FlagId = Id<Flag>

public enum class FlagStatus { ACTIVE, INACTIVE, ENTERED_IN_ERROR }

public class Flag(
    id: FlagId = FlagId(),
    public val patientId: PatientId,
    public val status: FlagStatus,
    public val code: CodeableConcept,
    public val period: ClinicalPeriod? = null,
    public val encounterId: EncounterId? = null,
    public val author: CareProvider? = null,
    public val categories: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<Flag>(id)
