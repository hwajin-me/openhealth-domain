package us.myong.openhealth.domain.model

public typealias ConditionId = Id<Condition>

public enum class ConditionStatus { ACTIVE, RECURRENCE, RELAPSE, INACTIVE, REMISSION, RESOLVED }

public enum class ConditionVerification {
    UNCONFIRMED,
    PROVISIONAL,
    DIFFERENTIAL,
    CONFIRMED,
    REFUTED,
    ENTERED_IN_ERROR,
}

public data class ConditionStage(
    public val summary: CodeableConcept,
    public val type: CodeableConcept? = null,
    public val assessments: ImmutableList<ObservationId> = immutableListOf(),
)

public class Condition(
    id: ConditionId = ConditionId(),
    public val patientId: PatientId,
    public val code: CodeableConcept,
    status: ConditionStatus?,
    public val verification: ConditionVerification? = null,
    public val onset: ClinicalTime? = null,
    abatement: ClinicalTime? = null,
    public val recordedAt: ClinicalTime? = null,
    public val encounterId: EncounterId? = null,
    public val categories: ImmutableList<CodeableConcept> = immutableListOf(),
    public val severity: CodeableConcept? = null,
    public val bodySites: ImmutableList<CodeableConcept> = immutableListOf(),
    public val stages: ImmutableList<ConditionStage> = immutableListOf(),
    public val evidence: ImmutableList<ObservationId> = immutableListOf(),
    public val recorder: CareProvider? = null,
) : AggregateRoot<Condition>(id) {
    public val diagnoses: ImmutableList<KcdDiagnosis> get() =
        ImmutableList(
            code.knownTerms.filterIsInstance<KcdDiagnosis>(),
        )

    init {
        require(verification != ConditionVerification.ENTERED_IN_ERROR || status == null)
        if (abatement != null) {
            require(
                status == ConditionStatus.INACTIVE ||
                    status == ConditionStatus.REMISSION ||
                    status == ConditionStatus.RESOLVED,
            )
            require(onset == null || !abatement.precedes(onset))
        }
    }

    public var status: ConditionStatus? = status
        private set

    public var abatement: ClinicalTime? = abatement
        private set

    public fun resolve(at: ClinicalTime) {
        check(verification != ConditionVerification.ENTERED_IN_ERROR && verification != ConditionVerification.REFUTED)
        check(status != ConditionStatus.RESOLVED)
        require(onset == null || !at.precedes(onset))
        abatement = at
        status = ConditionStatus.RESOLVED
    }
}
