package us.myong.openhealth.domain.model

import java.math.BigDecimal

public typealias NutritionIntakeId = Id<NutritionIntake>

public data class FoodPortion(
    public val food: CodeableConcept,
    public val amount: Quantity,
    public val allergens: ImmutableList<CodeableConcept> = immutableListOf(),
) {
    init {
        amount.requirePositiveAmount()
        require(amount.unit != null)
    }
}

/** Actual consumption may be recorded without a prescription. Null and explicit zero remain distinct. */
public class NutritionIntake(
    id: NutritionIntakeId = NutritionIntakeId(),
    override val source: MeasurementSource,
    public val foods: ImmutableList<FoodPortion> = immutableListOf(),
    public val waterMl: BigDecimal? = null,
    public val energyKcal: BigDecimal? = null,
    public val nutrients: ImmutableList<ObservationComponent> = immutableListOf(),
    public val orderId: NutritionOrderId? = null,
    public val waterContainer: WaterContainer? = null,
) : AggregateRoot<NutritionIntake>(id),
    HealthRecord {
    init {
        require(foods.isNotEmpty() || waterMl != null || energyKcal != null || nutrients.isNotEmpty())
        require(waterMl == null || waterMl.signum() >= 0)
        require(waterContainer == null || (waterMl != null && waterMl.signum() > 0))
        require(energyKcal == null || energyKcal.signum() >= 0)
        require(nutrients.distinctBy { it.code }.size == nutrients.size)
        for (component in nutrients) {
            val quantity = (component.result as? ObservationResult.Measured)?.quantity
            require(quantity != null && quantity.unit != null && quantity.value.signum() >= 0)
        }
    }
}
