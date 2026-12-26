package us.myong.openhealth.domain.model

public typealias SupplyRequestId = Id<SupplyRequest>

public enum class SupplyRequestStatus { DRAFT, ACTIVE, SUSPENDED, CANCELLED, COMPLETED, ENTERED_IN_ERROR, UNKNOWN }

public sealed interface SupplyItem {
    public data class Kind(
        public val code: CodeableConcept,
    ) : SupplyItem

    public data class Product(
        public val record: RecordLink<*>,
    ) : SupplyItem
}

public class SupplyRequest(
    id: SupplyRequestId = SupplyRequestId(),
    public val item: SupplyItem,
    public val quantity: Quantity,
    public val status: SupplyRequestStatus? = null,
    public val priority: RequestPriority? = null,
    public val supplier: OrganizationId? = null,
    public val requester: CareProvider? = null,
    public val deliverTo: RecordLink<*>? = null,
    public val occurrence: ClinicalTiming? = null,
) : AggregateRoot<SupplyRequest>(id) {
    init {
        quantity.requirePositiveAmount()
    }
}
