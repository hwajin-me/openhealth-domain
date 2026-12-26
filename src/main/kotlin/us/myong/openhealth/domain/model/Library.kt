package us.myong.openhealth.domain.model

public typealias LibraryId = Id<Library>

public class Library(
    id: LibraryId = LibraryId(),
    public val publication: Publication,
    public val type: CodeableConcept,
    public val purpose: String? = null,
    public val content: ImmutableList<Attachment> = immutableListOf(),
    public val dependencies: ImmutableList<Canonical> = immutableListOf(),
    public val topics: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<Library>(id) {
    init {
        require(purpose == null || purpose.isNotBlank())
    }
}
