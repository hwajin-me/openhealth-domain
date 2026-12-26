package us.myong.openhealth.domain.model

public typealias SupplyDeliveryId = Id<SupplyDelivery>

public enum class DeliveryStatus { IN_PROGRESS, COMPLETED, ABANDONED, ENTERED_IN_ERROR }

public class SupplyDelivery(
    id: SupplyDeliveryId = SupplyDeliveryId(),
    public val item: SupplyItem,
    public val quantity: Quantity,
    public val status: DeliveryStatus? = null,
    public val orders: ImmutableList<SupplyRequestId> = immutableListOf(),
    public val patientId: PatientId? = null,
    public val supplier: CareProvider? = null,
    public val destination: LocationId? = null,
    public val receivers: ImmutableList<CareProvider> = immutableListOf(),
    public val occurrence: ClinicalTiming? = null,
    public val itemType: SupplyItemType? = null,
) : AggregateRoot<SupplyDelivery>(id) {
    init {
        quantity.requirePositiveAmount()
    }
}
