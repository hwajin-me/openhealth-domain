package us.myong.openhealth.domain.model

public typealias NamingSystemId = Id<NamingSystem>

public enum class NamingSystemKind { CODESYSTEM, IDENTIFIER, ROOT }

public enum class NamingIdentifierType { OID, UUID, URI, OTHER }

public data class NamingIdentifier(
    public val type: NamingIdentifierType,
    public val value: String,
    public val preferred: Boolean? = null,
    public val period: ClinicalPeriod? = null,
) {
    init {
        require(value.isNotBlank())
    }
}

public class NamingSystem(
    id: NamingSystemId = NamingSystemId(),
    public val publication: Publication,
    public val kind: NamingSystemKind,
    public val date: ClinicalTime,
    public val identifiers: ImmutableList<NamingIdentifier>,
    public val responsible: String? = null,
    public val type: CodeableConcept? = null,
) : AggregateRoot<NamingSystem>(id) {
    init {
        require(identifiers.isNotEmpty())
        require(responsible == null || responsible.isNotBlank())
    }
}
