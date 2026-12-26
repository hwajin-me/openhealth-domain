package us.myong.openhealth.domain.model

import java.math.BigDecimal

public typealias EffectEvidenceSynthesisId = Id<EffectEvidenceSynthesis>

public data class EvidenceEstimate(
    public val type: CodeableConcept,
    public val value: BigDecimal,
    public val unit: MeasurementUnit? = null,
    public val sampleSize: Int? = null,
) {
    init {
        require(sampleSize == null || sampleSize > 0)
    }
}

public class EffectEvidenceSynthesis(
    id: EffectEvidenceSynthesisId = EffectEvidenceSynthesisId(),
    public val publication: Publication,
    public val population: EvidenceVariableId,
    public val exposure: EvidenceVariableId,
    public val alternative: EvidenceVariableId,
    public val outcome: EvidenceVariableId,
    public val effects: ImmutableList<EvidenceEstimate> = immutableListOf(),
) : AggregateRoot<EffectEvidenceSynthesis>(id) {
    init {
        require(exposure != alternative)
    }
}
