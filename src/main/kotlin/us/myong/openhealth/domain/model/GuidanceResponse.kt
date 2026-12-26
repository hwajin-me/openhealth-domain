package us.myong.openhealth.domain.model

public typealias GuidanceResponseId = Id<GuidanceResponse>

public enum class GuidanceStatus { SUCCESS, DATA_REQUESTED, DATA_REQUIRED, IN_PROGRESS, FAILURE, ENTERED_IN_ERROR }

public class GuidanceResponse(
    id: GuidanceResponseId = GuidanceResponseId(),
    public val module: Canonical,
    public val status: GuidanceStatus,
    public val patientId: PatientId? = null,
    public val occurrence: ClinicalTime? = null,
    public val performer: DeviceId? = null,
    public val result: RecordLink<*>? = null,
    public val reasons: ImmutableList<CodeableConcept> = immutableListOf(),
    public val issues: ImmutableList<OperationOutcomeId> = immutableListOf(),
) : AggregateRoot<GuidanceResponse>(id)
