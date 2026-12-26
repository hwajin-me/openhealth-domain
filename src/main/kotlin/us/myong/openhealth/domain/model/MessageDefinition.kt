package us.myong.openhealth.domain.model

public typealias MessageDefinitionId = Id<MessageDefinition>

public enum class MessageResponseRequest(
    wire: String,
) : BoundCode {
    ALWAYS("always"),
    ON_ERROR("on-error"),
    NEVER("never"),
    ON_SUCCESS("on-success"),
    ;

    override val code: Code = Code(wire)
}

public class MessageDefinition(
    id: MessageDefinitionId = MessageDefinitionId(),
    public val publication: Publication,
    public val date: ClinicalTime,
    public val event: Coding,
    public val focuses: ImmutableList<Code> = immutableListOf(),
    public val allowedResponses: ImmutableList<Canonical> = immutableListOf(),
    public val category: Code? = null,
    public val parent: Canonical? = null,
    public val responseRequired: MessageResponseRequest? = null,
) : AggregateRoot<MessageDefinition>(id) {
    public val messageCategory: MessageCategory? = category?.requireBinding(MessageCategory.entries)
    public val focusTypes: ImmutableList<R4ResourceType> = focuses.resourceTypes()
}
