package us.myong.openhealth.domain.model

public typealias CapabilityStatementId = Id<CapabilityStatement>

public enum class CapabilityKind { INSTANCE, CAPABILITY, REQUIREMENTS }

public class CapabilityStatement(
    id: CapabilityStatementId = CapabilityStatementId(),
    public val publication: Publication,
    public val date: ClinicalTime,
    public val kind: CapabilityKind,
    public val fhirVersion: Code,
    public val formats: ImmutableList<Code>,
    public val profiles: ImmutableList<Canonical> = immutableListOf(),
    public val implementationGuides: ImmutableList<Canonical> = immutableListOf(),
    public val operations: ImmutableList<Canonical> = immutableListOf(),
    public val patchFormats: ImmutableList<Code> = immutableListOf(),
) : AggregateRoot<CapabilityStatement>(id) {
    public val release: R4Version = requireNotNull(R4Version.from(fhirVersion))

    init {
        require(formats.isNotEmpty() && formats.all { it.isCapabilityFormat() })
        require(patchFormats.all { it.isMediaType() })
    }
}
