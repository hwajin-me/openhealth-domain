package us.myong.openhealth.domain.model

import java.time.Duration
import java.time.Instant

public typealias AICallLogId = Id<AICallLog>

/** Operational metadata only. No prompt text, response body or provider exception text. */
public class AICallLog(
    id: AICallLogId = AICallLogId(),
    public val model: AIModel,
    public val startedAt: Instant,
    public val duration: Duration,
    public val jobId: AIAnalysisJobId? = null,
    public val conversationId: AIConversationId? = null,
    public val usage: TokenUsage? = null,
    public val toolCallCount: Int = 0,
    public val errorCode: Code? = null,
) : AggregateRoot<AICallLog>(id) {
    init {
        require(!duration.isNegative && toolCallCount >= 0)
    }
}
