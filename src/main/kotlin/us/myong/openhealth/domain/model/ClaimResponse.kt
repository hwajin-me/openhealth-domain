package us.myong.openhealth.domain.model

public typealias ClaimResponseId = Id<ClaimResponse>

public class ClaimResponse(
    id: ClaimResponseId = ClaimResponseId(),
    public val status: FinancialStatus,
    public val type: CodeableConcept,
    public val use: ClaimUse,
    public val patientId: PatientId,
    public val created: ClinicalTime,
    public val insurer: OrganizationId,
    public val outcome: ProcessingOutcome,
    public val claim: ClaimId? = null,
    public val disposition: String? = null,
    public val adjudications: ImmutableList<Adjudication> = immutableListOf(),
    public val payment: Money? = null,
    public val errors: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<ClaimResponse>(id) {
    init {
        require(disposition == null || disposition.isNotBlank())
    }
}
