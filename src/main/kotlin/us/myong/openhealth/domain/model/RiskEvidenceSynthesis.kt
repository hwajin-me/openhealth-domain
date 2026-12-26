package us.myong.openhealth.domain.model

public typealias RiskEvidenceSynthesisId = Id<RiskEvidenceSynthesis>

public class RiskEvidenceSynthesis(
    id: RiskEvidenceSynthesisId = RiskEvidenceSynthesisId(),
    public val publication: Publication,
    public val population: EvidenceVariableId,
    public val outcome: EvidenceVariableId,
    public val exposure: EvidenceVariableId? = null,
    public val risk: EvidenceEstimate? = null,
    public val certainty: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<RiskEvidenceSynthesis>(id)
