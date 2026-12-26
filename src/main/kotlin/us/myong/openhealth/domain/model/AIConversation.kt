package us.myong.openhealth.domain.model

import java.time.Instant

public typealias AIConversationId = Id<AIConversation>

public enum class AIMessageRole { SYSTEM, USER, ASSISTANT, TOOL }

public data class TokenUsage(
    public val input: Long,
    public val output: Long,
) {
    init {
        require(input >= 0 && output >= 0)
        Math.addExact(input, output)
    }

    public val total: Long get() = input + output
}

/** Messages use content references so transcripts and attached records stay under adapter access controls. */
public data class AIMessage(
    public val id: Id<AIMessage>,
    public val role: AIMessageRole,
    public val content: Identifier,
    public val createdAt: Instant,
    public val usage: TokenUsage? = null,
    public val toolCalls: ImmutableList<Identifier> = immutableListOf(),
    public val respondsTo: Identifier? = null,
) {
    init {
        require((role == AIMessageRole.TOOL) == (respondsTo != null))
        require(toolCalls.isEmpty() || role == AIMessageRole.ASSISTANT)
        require(toolCalls.distinct().size == toolCalls.size)
    }
}

public class AIConversation(
    id: AIConversationId = AIConversationId(),
    public val session: Identifier,
    public val createdAt: Instant,
    public val patientId: PatientId? = null,
    public val prompt: AIPromptRevision? = null,
) : AggregateRoot<AIConversation>(id) {
    private val entries = linkedMapOf<Id<AIMessage>, AIMessage>()
    private val calls = mutableSetOf<Identifier>()
    private val awaiting = mutableSetOf<Identifier>()
    private var lastActivity = createdAt

    public val messages: ImmutableList<AIMessage> get() = ImmutableList(entries.values)

    public var totalTokens: Long = 0
        private set

    public var endedAt: Instant? = null
        private set

    public fun append(message: AIMessage) {
        check(endedAt == null)
        require(message.createdAt >= lastActivity && message.id !in entries)
        require(message.toolCalls.none { it in calls })
        val reply = message.respondsTo
        if (reply != null) require(reply in awaiting)
        val tokens = Math.addExact(totalTokens, message.usage?.total ?: 0L)
        if (reply != null) awaiting.remove(reply)
        calls.addAll(message.toolCalls)
        awaiting.addAll(message.toolCalls)
        entries[message.id] = message
        totalTokens = tokens
        lastActivity = message.createdAt
    }

    public fun end(at: Instant) {
        check(endedAt == null && awaiting.isEmpty())
        require(at >= lastActivity)
        endedAt = at
    }
}
