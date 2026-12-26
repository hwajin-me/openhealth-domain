package us.myong.openhealth.domain.model

public typealias MeasureId = Id<Measure>

public data class MeasurePopulation(
    public val code: CodeableConcept,
    public val criteria: Code,
    public val description: String? = null,
)

public class Measure(
    id: MeasureId = MeasureId(),
    public val publication: Publication,
    public val scoring: CodeableConcept,
    public val populations: ImmutableList<MeasurePopulation>,
    public val libraries: ImmutableList<Canonical> = immutableListOf(),
    public val effectivePeriod: ClinicalPeriod? = null,
    public val improvement: ImprovementNotation? = null,
) : AggregateRoot<Measure>(id) {
    init {
        require(populations.isNotEmpty())
    }
}
