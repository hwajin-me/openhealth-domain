package us.myong.openhealth.domain.model

import java.math.BigDecimal

/** R4 keeps errors and out-of-range readings distinct from numeric zero. */
public sealed interface SampleValue {
    public data class Reading(
        public val value: BigDecimal,
    ) : SampleValue

    public data object Error : SampleValue

    public data object BelowLimit : SampleValue

    public data object AboveLimit : SampleValue
}

public data class SampledData(
    public val origin: Quantity,
    public val periodMilliseconds: BigDecimal,
    public val dimensions: Int,
    public val samples: ImmutableList<SampleValue> = immutableListOf(),
    public val factor: BigDecimal? = null,
    public val lowerLimit: BigDecimal? = null,
    public val upperLimit: BigDecimal? = null,
) {
    init {
        require(origin.comparator == null)
        require(periodMilliseconds.signum() > 0 && dimensions > 0)
        require(samples.size % dimensions == 0) { "Incomplete sample frame" }
        require(lowerLimit == null || upperLimit == null || lowerLimit <= upperLimit)
    }

    public val frameCount: Int get() = samples.size / dimensions

    public fun reading(
        frame: Int,
        channel: Int,
    ): SampleValue {
        require(frame in 0 until frameCount && channel in 0 until dimensions)
        val raw = samples[frame * dimensions + channel]
        if (raw !is SampleValue.Reading) return raw
        return SampleValue.Reading(origin.value + raw.value * (factor ?: BigDecimal.ONE))
    }
}
