package us.myong.openhealth.domain.model

public typealias MolecularSequenceId = Id<MolecularSequence>

public enum class CoordinateSystem { ZERO_BASED, ONE_BASED }

public enum class SequenceType(
    wire: String,
) : BoundCode {
    DNA("dna"),
    RNA("rna"),
    AMINO_ACID("aa"),
    ;

    override val code: Code = Code(wire)
}

public data class SequenceVariant(
    public val start: Int,
    public val end: Int,
    public val observed: String,
    public val reference: String,
) {
    init {
        require(start >= 0 && end >= start)
        require(observed != reference)
    }
}

public class MolecularSequence(
    id: MolecularSequenceId = MolecularSequenceId(),
    public val coordinateSystem: CoordinateSystem,
    public val patientId: PatientId? = null,
    public val sample: SpecimenId? = null,
    public val reference: Identifier? = null,
    public val variants: ImmutableList<SequenceVariant> = immutableListOf(),
    public val type: SequenceType? = null,
) : AggregateRoot<MolecularSequence>(id) {
    init {
        require(coordinateSystem != CoordinateSystem.ONE_BASED || variants.all { it.start > 0 })
    }
}
