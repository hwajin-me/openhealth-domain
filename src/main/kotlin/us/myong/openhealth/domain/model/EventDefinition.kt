package us.myong.openhealth.domain.model

public typealias EventDefinitionId = Id<EventDefinition>

public data class ClinicalTrigger(
    public val type: Code,
    public val name: Code? = null,
    public val timing: Schedule? = null,
    public val dataType: Code? = null,
) {
    public val triggerType: TriggerType = type.requireBinding(TriggerType.entries)
    public val dataRequirement: R4Type? = dataType?.let { requireNotNull(R4Type.from(it)) }

    init {
        require(timing == null || dataType == null)
        when (triggerType) {
            TriggerType.NAMED_EVENT -> require(name != null)
            TriggerType.PERIODIC -> require(timing != null)
            else -> require(dataType != null)
        }
    }
}

public class EventDefinition(
    id: EventDefinitionId = EventDefinitionId(),
    public val publication: Publication,
    public val triggers: ImmutableList<ClinicalTrigger>,
    public val purpose: String? = null,
    public val usage: String? = null,
) : AggregateRoot<EventDefinition>(id) {
    init {
        require(triggers.isNotEmpty())
        require(purpose == null || purpose.isNotBlank())
        require(usage == null || usage.isNotBlank())
    }
}
