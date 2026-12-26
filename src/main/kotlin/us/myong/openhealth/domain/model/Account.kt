package us.myong.openhealth.domain.model

public typealias AccountId = Id<Account>

public enum class AccountStatus { ACTIVE, INACTIVE, ENTERED_IN_ERROR, ON_HOLD, UNKNOWN }

public class Account(
    id: AccountId = AccountId(),
    public val status: AccountStatus,
    public val patientId: PatientId,
    public val name: String? = null,
    public val servicePeriod: ClinicalPeriod? = null,
    public val owner: OrganizationId? = null,
    public val coverages: ImmutableList<CoverageId> = immutableListOf(),
    public val guarantors: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val partOf: AccountId? = null,
) : AggregateRoot<Account>(id) {
    init {
        require(name == null || name.isNotBlank())
        require(partOf != id)
        require(coverages.distinct().size == coverages.size)
    }
}
