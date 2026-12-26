package us.myong.openhealth.domain.model

import java.time.Instant

/** Local facility categories from the original OpenHealth directory. A provider class code is independent. */
public enum class FacilityType(
    public val code: String,
) {
    PHARMACY("pharmacy"),
    DENTAL("dental"),
    ORIENTAL_MEDICINE("oriental_medicine"),
    HOSPITAL("hospital"),
    CLINIC("clinic"),
    TESTING_FACILITY("testing_facility"),
    ;

    public companion object {
        public fun from(code: String): FacilityType? = entries.find { it.code == code }
    }
}

public data class PhysicianCounts(
    public val total: Int? = null,
    public val general: Int? = null,
    public val specialists: Int? = null,
    public val koreanMedicine: Int? = null,
    public val dentists: Int? = null,
) {
    init {
        val counts = listOfNotNull(total, general, specialists, koreanMedicine, dentists)
        require(counts.isNotEmpty() && counts.all { it >= 0 })
        if (total != null) require(counts.all { it <= total })
    }
}

public data class FacilityDetails(
    public val type: FacilityType,
    public val ykiho: Identifier? = null,
    public val classification: Coding? = null,
    public val province: Coding? = null,
    public val district: Coding? = null,
    public val established: ClinicalDate? = null,
    public val website: Namespace? = null,
    public val physicians: PhysicianCounts? = null,
    public val sourceUpdatedAt: Instant? = null,
)

public data class FacilityDetailsChanged(
    override val aggregateId: OrganizationId,
    public val context: ActionContext,
) : DomainEvent<Organization>

public data class OrganizationMoved(
    override val aggregateId: OrganizationId,
    public val previousParent: OrganizationId?,
    public val newParent: OrganizationId?,
    public val context: ActionContext,
) : DomainEvent<Organization>
