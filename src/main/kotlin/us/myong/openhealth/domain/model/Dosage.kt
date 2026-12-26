package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.LocalTime

public enum class TimeUnit { SECOND, MINUTE, HOUR, DAY, WEEK, MONTH, YEAR }

public data class Frequency(
    public val occurrences: Int,
    public val period: BigDecimal,
    public val unit: TimeUnit,
) {
    init {
        require(occurrences > 0 && period.signum() > 0)
    }
}

public data class Schedule(
    public val frequency: Frequency? = null,
    public val timesOfDay: ImmutableList<LocalTime> = immutableListOf(),
    public val bounds: ClinicalPeriod? = null,
    public val code: CodeableConcept? = null,
) {
    init {
        require(frequency != null || timesOfDay.isNotEmpty() || bounds != null || code != null)
    }
}

public sealed interface Dose {
    public data class Exact(
        public val amount: Quantity,
    ) : Dose {
        init {
            amount.requirePositiveAmount()
        }
    }

    public data class Range(
        public val amounts: QuantityRange,
    ) : Dose {
        init {
            amounts.low?.requirePositiveAmount()
            amounts.high?.requirePositiveAmount()
        }
    }
}

public sealed interface AsNeeded {
    public data class Required(
        public val value: Boolean,
    ) : AsNeeded

    public data class ForCondition(
        public val reason: CodeableConcept,
    ) : AsNeeded
}

public data class Dosage(
    public val instructions: String? = null,
    public val dose: Dose? = null,
    public val schedule: Schedule? = null,
    public val route: CodeableConcept? = null,
    public val site: CodeableConcept? = null,
    public val method: CodeableConcept? = null,
    public val asNeeded: AsNeeded? = null,
    public val maximumPerAdministration: Quantity? = null,
    public val sequence: Int? = null,
) {
    init {
        require(instructions == null || instructions.isNotBlank())
        require(instructions != null || dose != null || schedule != null || asNeeded != null || route != null)
        require(sequence == null || sequence > 0)
        maximumPerAdministration?.requirePositiveAmount()
    }
}
