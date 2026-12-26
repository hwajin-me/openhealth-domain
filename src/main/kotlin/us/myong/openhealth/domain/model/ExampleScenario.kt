package us.myong.openhealth.domain.model

public typealias ExampleScenarioId = Id<ExampleScenario>

public data class ScenarioStep(
    public val operation: Code,
    public val initiator: Code,
    public val receiver: Code,
)

public class ExampleScenario(
    id: ExampleScenarioId = ExampleScenarioId(),
    public val publication: Publication,
    public val actors: ImmutableList<Code> = immutableListOf(),
    public val instances: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val steps: ImmutableList<ScenarioStep> = immutableListOf(),
) : AggregateRoot<ExampleScenario>(id) {
    init {
        require(steps.all { it.initiator in actors && it.receiver in actors })
    }
}
