package us.myong.openhealth.domain.model

public typealias MedicinalProductAuthorizationId = Id<MedicinalProductAuthorization>

public class MedicinalProductAuthorization(
    id: MedicinalProductAuthorizationId = MedicinalProductAuthorizationId(),
    public val product: MedicinalProductId,
    public val holder: OrganizationId,
    public val authorization: Identifier,
    public val countries: ImmutableList<CodeableConcept>,
    public val status: CodeableConcept? = null,
    public val validity: ClinicalPeriod? = null,
    public val regulator: OrganizationId? = null,
    public val renewalDate: ClinicalDate? = null,
) : AggregateRoot<MedicinalProductAuthorization>(id) {
    init {
        require(countries.isNotEmpty())
    }
}
