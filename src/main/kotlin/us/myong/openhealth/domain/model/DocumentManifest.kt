package us.myong.openhealth.domain.model

public typealias DocumentManifestId = Id<DocumentManifest>

public class DocumentManifest(
    id: DocumentManifestId = DocumentManifestId(),
    public val status: DocumentStatus,
    public val content: ImmutableList<RecordLink<*>>,
    public val patientId: PatientId? = null,
    public val type: CodeableConcept? = null,
    public val created: ClinicalTime? = null,
    public val authors: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val recipients: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val source: Namespace? = null,
    public val description: String? = null,
) : AggregateRoot<DocumentManifest>(id) {
    init {
        require(content.isNotEmpty())
        require(description == null || description.isNotBlank())
        require(content.distinct().size == content.size)
    }
}
