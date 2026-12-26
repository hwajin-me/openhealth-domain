package us.myong.openhealth.domain.model

public typealias SubstanceReferenceInformationId = Id<SubstanceReferenceInformation>

public class SubstanceReferenceInformation(
    id: SubstanceReferenceInformationId = SubstanceReferenceInformationId(),
    public val classification: CodeableConcept,
    public val genes: ImmutableList<CodeableConcept> = immutableListOf(),
    public val targets: ImmutableList<CodeableConcept> = immutableListOf(),
    public val sources: ImmutableList<DocumentReferenceId> = immutableListOf(),
    public val comment: String? = null,
) : AggregateRoot<SubstanceReferenceInformation>(id) {
    init {
        require(comment == null || comment.isNotBlank())
    }
}
