package us.myong.openhealth.domain.model

public typealias TerminologyCapabilitiesId = Id<TerminologyCapabilities>

public enum class CodeSearchSupport(
    wire: String,
) : BoundCode {
    EXPLICIT("explicit"),
    ALL("all"),
    ;

    override val code: Code = Code(wire)
}

public class TerminologyCapabilities(
    id: TerminologyCapabilitiesId = TerminologyCapabilitiesId(),
    public val publication: Publication,
    public val date: ClinicalTime,
    public val kind: CapabilityKind,
    public val systems: ImmutableList<Canonical> = immutableListOf(),
    public val supportsTranslation: Boolean? = null,
    public val supportsValidation: Boolean? = null,
    public val codeSearch: CodeSearchSupport? = null,
) : AggregateRoot<TerminologyCapabilities>(id)
