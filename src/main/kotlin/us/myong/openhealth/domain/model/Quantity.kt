package us.myong.openhealth.domain.model

import java.math.BigDecimal

public data class MeasurementUnit(
    public val display: String? = null,
    public val code: Code? = null,
    public val system: Namespace? = null,
) {
    init {
        require(display == null || display.isNotBlank())
        require(display != null || code != null)
        require((code == null) == (system == null)) { "A coded unit needs both code and system" }
    }

    internal fun equivalentTo(other: MeasurementUnit): Boolean =
        if (system != null && other.system != null) system == other.system && code == other.code else this == other
}

public enum class QuantityComparator { LESS_THAN, LESS_OR_EQUAL, GREATER_OR_EQUAL, GREATER_THAN }

public data class Quantity(
    public val value: BigDecimal,
    public val unit: MeasurementUnit? = null,
    public val comparator: QuantityComparator? = null,
) {
    internal fun requirePositiveAmount() {
        require(value.signum() > 0 && comparator == null) { "Expected a positive, exact amount" }
    }
}

public data class QuantityRange(
    public val low: Quantity? = null,
    public val high: Quantity? = null,
) {
    init {
        require(low != null || high != null)
        require(low?.comparator == null && high?.comparator == null)
        if (low != null && high != null) {
            require(low.unit == high.unit || (high.unit != null && low.unit?.equivalentTo(high.unit) == true)) {
                "Range bounds must use the same unit"
            }
            require(low.value <= high.value) { "Range is reversed" }
        }
    }
}

public data class Ratio(
    public val numerator: Quantity,
    public val denominator: Quantity,
) {
    init {
        require(denominator.value.signum() != 0) { "Zero denominator" }
    }
}
