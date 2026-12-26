package us.myong.openhealth.domain.model

public typealias ClinicalListId = Id<ClinicalList>

public enum class ListStatus { CURRENT, RETIRED, ENTERED_IN_ERROR }

public enum class ListMode { WORKING, SNAPSHOT, CHANGES }

public data class ListEntry(
    public val item: RecordLink<*>,
    public val flag: CodeableConcept? = null,
    public val deleted: Boolean? = null,
    public val date: ClinicalTime? = null,
)

public class ClinicalList(
    id: ClinicalListId = ClinicalListId(),
    public val status: ListStatus,
    public val mode: ListMode,
    public val patientId: PatientId? = null,
    public val title: String? = null,
    public val code: CodeableConcept? = null,
    public val encounterId: EncounterId? = null,
    public val entries: ImmutableList<ListEntry> = immutableListOf(),
    public val emptyReason: CodeableConcept? = null,
) : AggregateRoot<ClinicalList>(id) {
    init {
        require(title == null || title.isNotBlank())
        require(entries.isEmpty() || emptyReason == null)
        require(mode == ListMode.CHANGES || entries.none { it.deleted == true })
    }
}
