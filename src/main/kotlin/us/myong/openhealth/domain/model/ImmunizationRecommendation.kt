package us.myong.openhealth.domain.model

public typealias ImmunizationRecommendationId = Id<ImmunizationRecommendation>

public data class ImmunizationForecast(
    public val status: CodeableConcept,
    public val vaccines: ImmutableList<CodeableConcept>,
    public val targetDisease: CodeableConcept? = null,
    public val due: ClinicalTime? = null,
    public val supportingDoses: ImmutableList<ImmunizationId> = immutableListOf(),
) {
    init {
        require(targetDisease != null || vaccines.isNotEmpty())
    }
}

public class ImmunizationRecommendation(
    id: ImmunizationRecommendationId = ImmunizationRecommendationId(),
    public val patientId: PatientId,
    public val date: ClinicalTime,
    public val recommendations: ImmutableList<ImmunizationForecast>,
    public val authority: OrganizationId? = null,
) : AggregateRoot<ImmunizationRecommendation>(id) {
    init {
        require(recommendations.isNotEmpty())
    }
}
