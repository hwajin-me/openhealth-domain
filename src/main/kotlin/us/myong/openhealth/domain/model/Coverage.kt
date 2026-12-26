package us.myong.openhealth.domain.model

public typealias CoverageId = Id<Coverage>

public enum class CoverageStatus { ACTIVE, CANCELLED, DRAFT, ENTERED_IN_ERROR }

public sealed interface Payor {
    public data class Insurer(
        public val organizationId: OrganizationId,
    ) : Payor

    public data class Individual(
        public val patientId: PatientId,
    ) : Payor
}

public data class CoverageClass(
    public val type: CodeableConcept,
    public val value: String,
    public val name: String? = null,
) {
    init {
        require(value.isNotBlank() && (name == null || name.isNotBlank()))
    }
}

public class Coverage(
    id: CoverageId = CoverageId(),
    public val beneficiary: PatientId,
    public val status: CoverageStatus,
    public val payors: ImmutableList<Payor>,
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    public val type: CodeableConcept? = null,
    public val subscriberId: String? = null,
    public val relationship: CodeableConcept? = null,
    public val period: ClinicalPeriod? = null,
    public val classes: ImmutableList<CoverageClass> = immutableListOf(),
    public val order: Int? = null,
) : AggregateRoot<Coverage>(id) {
    init {
        require(payors.isNotEmpty())
        require(subscriberId == null || subscriberId.isNotBlank())
        require(order == null || order > 0)
    }
}
