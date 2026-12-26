package us.myong.openhealth.domain.model

public typealias DeviceDefinitionId = Id<DeviceDefinition>

public class DeviceDefinition(
    id: DeviceDefinitionId = DeviceDefinitionId(),
    public val name: String,
    public val type: CodeableConcept,
    public val manufacturer: OrganizationId? = null,
    public val model: String? = null,
    public val capabilities: ImmutableList<CodeableConcept> = immutableListOf(),
    public val materials: ImmutableList<CodeableConcept> = immutableListOf(),
    public val parent: DeviceDefinitionId? = null,
) : AggregateRoot<DeviceDefinition>(id) {
    init {
        require(name.isNotBlank())
        require(model == null || model.isNotBlank())
    }
}
