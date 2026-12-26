package us.myong.openhealth.domain.model

public typealias CompositionId = Id<Composition>

public enum class Confidentiality(
    wire: String,
) : BoundCode {
    UNRESTRICTED("U"),
    LOW("L"),
    MODERATE("M"),
    NORMAL("N"),
    RESTRICTED("R"),
    VERY_RESTRICTED("V"),
    ;

    override val code: Code = Code(wire)
}

public enum class CompositionStatus { PRELIMINARY, FINAL, AMENDED, ENTERED_IN_ERROR }

public data class DocumentSection(
    public val title: String,
    public val code: CodeableConcept? = null,
    public val narrative: String? = null,
    public val entries: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val emptyReason: CodeableConcept? = null,
) {
    init {
        require(title.isNotBlank() && (narrative == null || narrative.isNotBlank()))
        require(narrative != null || entries.isNotEmpty() || emptyReason != null)
        require(entries.isEmpty() || emptyReason == null)
    }
}

public class Composition(
    id: CompositionId = CompositionId(),
    public val status: CompositionStatus,
    public val type: CodeableConcept,
    public val date: ClinicalTime,
    public val authors: ImmutableList<RecordLink<*>>,
    public val title: String,
    public val patientId: PatientId? = null,
    public val encounterId: EncounterId? = null,
    public val custodian: OrganizationId? = null,
    public val sections: ImmutableList<DocumentSection> = immutableListOf(),
    public val attesters: ImmutableList<CareProvider> = immutableListOf(),
    public val confidentiality: Confidentiality? = null,
) : AggregateRoot<Composition>(id) {
    init {
        require(authors.isNotEmpty())
        require(title.isNotBlank())
    }
}
