package us.myong.openhealth.domain.model

public typealias CatalogEntryId = Id<CatalogEntry>

public class CatalogEntry(
    id: CatalogEntryId = CatalogEntryId(),
    public val orderable: Boolean,
    public val item: RecordLink<*>,
    public val type: CodeableConcept? = null,
    public val status: PublicationStatus? = null,
    public val updated: ClinicalTime? = null,
    public val validity: ClinicalPeriod? = null,
    public val additionalCodes: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<CatalogEntry>(id)
