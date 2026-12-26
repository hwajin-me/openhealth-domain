package us.myong.openhealth.domain.model

public typealias TestScriptId = Id<TestScript>

public data class TestCase(
    public val name: Code,
    public val operations: ImmutableList<Code>,
) {
    init {
        require(operations.isNotEmpty())
    }
}

public class TestScript(
    id: TestScriptId = TestScriptId(),
    public val publication: Publication,
    public val profiles: ImmutableList<Canonical> = immutableListOf(),
    public val cases: ImmutableList<TestCase>,
) : AggregateRoot<TestScript>(id) {
    init {
        require(cases.isNotEmpty())
        require(cases.distinctBy { it.name }.size == cases.size)
    }
}
