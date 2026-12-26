package us.myong.openhealth.domain.model

import java.time.Instant

public typealias DocumentReferenceId = Id<DocumentReference>

public enum class DocumentStatus { CURRENT, SUPERSEDED, ENTERED_IN_ERROR }

public class DocumentReference(
    id: DocumentReferenceId = DocumentReferenceId(),
    status: DocumentStatus,
    public val content: ImmutableList<Attachment>,
    public val patientId: PatientId? = null,
    public val type: CodeableConcept? = null,
    public val categories: ImmutableList<CodeableConcept> = immutableListOf(),
    public val created: Instant? = null,
    public val authors: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val encounter: EncounterId? = null,
    public val custodian: OrganizationId? = null,
    public val confidentiality: ImmutableList<CodeableConcept> = immutableListOf(),
    public val period: ClinicalPeriod? = null,
    public val replaces: DocumentReferenceId? = null,
    public val description: String? = null,
    public val docStatus: CompositionStatus? = null,
) : AggregateRoot<DocumentReference>(id) {
    init {
        require(content.isNotEmpty())
        require(description == null || description.isNotBlank())
        require(replaces != id)
    }

    public var status: DocumentStatus = status
        private set

    public fun supersedeWith(replacement: DocumentReference) {
        check(status == DocumentStatus.CURRENT)
        require(replacement.replaces == id && replacement.patientId == patientId)
        require(replacement.status == DocumentStatus.CURRENT)
        status = DocumentStatus.SUPERSEDED
    }
}
