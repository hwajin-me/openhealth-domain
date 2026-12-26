package us.myong.openhealth.domain.model

public typealias DeviceUseStatementId = Id<DeviceUseStatement>

public enum class DeviceUseStatus { ACTIVE, COMPLETED, ENTERED_IN_ERROR, INTENDED, STOPPED, ON_HOLD }

public class DeviceUseStatement(
    id: DeviceUseStatementId = DeviceUseStatementId(),
    public val status: DeviceUseStatus,
    public val patientId: PatientId,
    public val device: DeviceId,
    public val timing: ClinicalTiming? = null,
    public val recorded: ClinicalTime? = null,
    public val bodySite: CodeableConcept? = null,
    public val source: InformationSource? = null,
    public val reasons: ImmutableList<ConditionId> = immutableListOf(),
) : AggregateRoot<DeviceUseStatement>(id)
