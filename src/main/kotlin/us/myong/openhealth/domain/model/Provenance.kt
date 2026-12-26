package us.myong.openhealth.domain.model

import java.time.Instant

public typealias ProvenanceId = Id<Provenance>

public data class ProvenanceAgent(
    public val who: RecordLink<*>,
    public val role: CodeableConcept? = null,
    public val onBehalfOf: RecordLink<*>? = null,
) {
    init {
        require(who != onBehalfOf)
    }
}

public enum class ProvenanceRole { DERIVATION, REVISION, QUOTATION, SOURCE, REMOVAL }

public data class ProvenanceEntity(
    public val role: ProvenanceRole,
    public val what: RecordVersion,
)

public class Provenance(
    id: ProvenanceId = ProvenanceId(),
    public val targets: ImmutableList<RecordVersion>,
    public val recorded: Instant,
    public val agents: ImmutableList<ProvenanceAgent>,
    public val occurred: ClinicalTiming? = null,
    public val activity: CodeableConcept? = null,
    public val entities: ImmutableList<ProvenanceEntity> = immutableListOf(),
    public val policies: ImmutableList<Namespace> = immutableListOf(),
) : AggregateRoot<Provenance>(id) {
    init {
        require(targets.isNotEmpty())
        require(agents.isNotEmpty())
        require(targets.distinct().size == targets.size)
    }
}
