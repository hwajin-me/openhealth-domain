package us.myong.openhealth.domain.model

public typealias DeviceId = Id<Device>

public enum class DeviceStatus { ACTIVE, INACTIVE, ENTERED_IN_ERROR, UNKNOWN }

public class Device(
    id: DeviceId = DeviceId(),
    public val type: CodeableConcept,
    public val identifiers: ImmutableList<Identifier> = immutableListOf(),
    public val status: DeviceStatus? = null,
    public val serialNumber: String? = null,
    public val lotNumber: String? = null,
    public val manufacturer: String? = null,
    public val modelNumber: String? = null,
    public val patientId: PatientId? = null,
    public val owner: OrganizationId? = null,
    public val location: LocationId? = null,
    public val definition: DeviceDefinitionId? = null,
    public val parent: DeviceId? = null,
    public val expiration: ClinicalTime? = null,
) : AggregateRoot<Device>(id) {
    init {
        require(serialNumber == null || serialNumber.isNotBlank())
        require(lotNumber == null || lotNumber.isNotBlank())
        require(manufacturer == null || manufacturer.isNotBlank())
        require(modelNumber == null || modelNumber.isNotBlank())
        require(parent != id)
    }
}
