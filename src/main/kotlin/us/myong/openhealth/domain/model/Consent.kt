package us.myong.openhealth.domain.model

public typealias ConsentId = Id<Consent>

public enum class ConsentStatus { DRAFT, PROPOSED, ACTIVE, REJECTED, INACTIVE, ENTERED_IN_ERROR }

public enum class ConsentDecision { PERMIT, DENY }

public data class ConsentProvision(
    public val decision: ConsentDecision,
    public val actor: RecordLink<*>,
    public val action: Coding,
    public val purpose: Coding,
    public val validity: TimeWindow? = null,
    public val records: ImmutableList<RecordLink<*>> = immutableListOf(),
)

public class Consent(
    id: ConsentId = ConsentId(),
    public val patientId: PatientId,
    status: ConsentStatus,
    public val scope: CodeableConcept,
    public val categories: ImmutableList<CodeableConcept>,
    public val signedAt: ClinicalTime? = null,
    public val performers: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val source: DocumentReferenceId? = null,
    public val provisions: ImmutableList<ConsentProvision> = immutableListOf(),
) : AggregateRoot<Consent>(id) {
    init {
        require(categories.isNotEmpty())
    }

    public var status: ConsentStatus = status
        private set

    public fun revoke() {
        check(status == ConsentStatus.ACTIVE)
        status = ConsentStatus.INACTIVE
    }
}
