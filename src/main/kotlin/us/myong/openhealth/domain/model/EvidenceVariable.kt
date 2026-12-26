package us.myong.openhealth.domain.model

public typealias EvidenceVariableId = Id<EvidenceVariable>

public class EvidenceVariable(
    id: EvidenceVariableId = EvidenceVariableId(),
    public val publication: Publication,
    public val characteristics: ImmutableList<StudyCharacteristic>,
    public val type: Code? = null,
    public val description: String? = null,
) : AggregateRoot<EvidenceVariable>(id) {
    public val variableType: EvidenceVariableType? = type?.requireBinding(EvidenceVariableType.entries)

    init {
        require(characteristics.isNotEmpty())
        require(description == null || description.isNotBlank())
    }
}
