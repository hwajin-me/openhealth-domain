package us.myong.openhealth.domain.model

public typealias ResearchElementDefinitionId = Id<ResearchElementDefinition>

public enum class ResearchElementType { POPULATION, EXPOSURE, OUTCOME }

public data class StudyCharacteristic(
    public val definition: Canonical,
    public val exclude: Boolean? = null,
    public val time: ClinicalTiming? = null,
)

public class ResearchElementDefinition(
    id: ResearchElementDefinitionId = ResearchElementDefinitionId(),
    public val publication: Publication,
    public val type: ResearchElementType,
    public val characteristics: ImmutableList<StudyCharacteristic>,
    public val libraries: ImmutableList<Canonical> = immutableListOf(),
    public val variableType: EvidenceVariableType? = null,
) : AggregateRoot<ResearchElementDefinition>(id) {
    init {
        require(characteristics.isNotEmpty())
    }
}
