package us.myong.openhealth.domain.model

public typealias MessageHeaderId = Id<MessageHeader>

public class MessageHeader(
    id: MessageHeaderId = MessageHeaderId(),
    public val event: Coding,
    public val source: Namespace,
    public val destinations: ImmutableList<Namespace> = immutableListOf(),
    public val sender: RecordLink<*>? = null,
    public val author: RecordLink<*>? = null,
    public val focus: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val responseTo: MessageHeaderId? = null,
    public val outcome: OperationOutcomeId? = null,
) : AggregateRoot<MessageHeader>(id)
