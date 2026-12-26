package us.myong.openhealth.domain.model

public typealias EndpointId = Id<Endpoint>

public enum class EndpointStatus { ACTIVE, SUSPENDED, ERROR, OFF, ENTERED_IN_ERROR, TEST }

public class Endpoint(
    id: EndpointId = EndpointId(),
    public val status: EndpointStatus,
    public val connectionType: Coding,
    public val payloadTypes: ImmutableList<CodeableConcept>,
    public val address: Namespace,
    public val name: String? = null,
    public val organization: OrganizationId? = null,
    public val period: ClinicalPeriod? = null,
    public val mimeTypes: ImmutableList<Code> = immutableListOf(),
) : AggregateRoot<Endpoint>(id) {
    init {
        require(payloadTypes.isNotEmpty())
        require(mimeTypes.all { it.isMediaType() })
        require(name == null || name.isNotBlank())
    }
}
