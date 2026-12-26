package us.myong.openhealth.domain.model

import java.math.BigDecimal

public typealias AIPromptId = Id<AIPrompt>

public data class AIPromptRevision(
    public val promptId: AIPromptId,
    public val version: Long,
) {
    init {
        require(version > 0)
    }
}

public data class AIPromptSettings(
    public val model: AIModel,
    public val maximumTokens: Int,
    public val temperature: BigDecimal,
    public val variables: ImmutableList<Code> = immutableListOf(),
) {
    init {
        require(maximumTokens > 0 && temperature.signum() >= 0)
        require(variables.distinct().size == variables.size)
    }
}

public class AIPrompt(
    id: AIPromptId = AIPromptId(),
    public val name: String,
    public val settings: AIPromptSettings,
    public val template: String,
    public val revision: Long,
    public val category: Code? = null,
    public val systemPrompt: Boolean = false,
    active: Boolean = true,
) : AggregateRoot<AIPrompt>(id) {
    init {
        require(name.isNotBlank() && template.isNotBlank() && revision > 0)
    }

    public var active: Boolean = active
        private set

    public fun select(): AIPromptRevision {
        check(active)
        return AIPromptRevision(id, revision)
    }

    public fun retire() {
        check(active)
        active = false
    }
}
