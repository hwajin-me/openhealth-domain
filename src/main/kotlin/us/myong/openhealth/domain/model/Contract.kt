package us.myong.openhealth.domain.model

public typealias ContractId = Id<Contract>

public enum class ContractStatus {
    AMENDED,
    APPENDED,
    CANCELLED,
    DISPUTED,
    ENTERED_IN_ERROR,
    EXECUTABLE,
    EXECUTED,
    NEGOTIABLE,
    OFFERED,
    POLICY,
    REJECTED,
    RENEWED,
    REVOKED,
    RESOLVED,
    TERMINATED,
}

public class Contract(
    id: ContractId = ContractId(),
    public val status: ContractStatus,
    public val parties: ImmutableList<RecordLink<*>>,
    public val terms: ImmutableList<CodeableConcept>,
    public val issued: ClinicalTime? = null,
    public val applies: ClinicalPeriod? = null,
    public val source: DocumentReferenceId? = null,
    public val legallyBinding: Attachment? = null,
) : AggregateRoot<Contract>(id) {
    init {
        require(parties.isNotEmpty())
        require(terms.isNotEmpty())
    }
}
