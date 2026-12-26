package us.myong.openhealth.domain.model

public typealias BodyStructureId = Id<BodyStructure>

public class BodyStructure(
    id: BodyStructureId = BodyStructureId(),
    public val patientId: PatientId,
    public val location: CodeableConcept,
    public val morphology: CodeableConcept? = null,
    public val qualifiers: ImmutableList<CodeableConcept> = immutableListOf(),
    public val images: ImmutableList<Attachment> = immutableListOf(),
    public val description: String? = null,
    public val active: Boolean? = null,
) : AggregateRoot<BodyStructure>(id) {
    init {
        require(description == null || description.isNotBlank())
    }
}
