package us.myong.openhealth.domain.model

import java.math.BigDecimal

public typealias BodyCompositionId = Id<BodyComposition>

public enum class BodyRegion { RIGHT_ARM, LEFT_ARM, TRUNK, RIGHT_LEG, LEFT_LEG }

/** Units describe the measurements, independent of a vendor's field names or unverified terminology. */
public enum class BodyMetric(
    public val clinicalUnit: ClinicalUnit,
) {
    WEIGHT(ClinicalUnit.KILOGRAM),
    BODY_MASS_INDEX(ClinicalUnit.KILOGRAM_PER_SQUARE_METRE),
    FAT_PERCENT(ClinicalUnit.PERCENT),
    TOTAL_BODY_WATER(ClinicalUnit.LITRE),
    BASAL_METABOLIC_RATE(ClinicalUnit.KILOCALORIE_PER_DAY),
    FAT_MASS(ClinicalUnit.KILOGRAM),
    SKELETAL_MUSCLE(ClinicalUnit.KILOGRAM),
    FAT_FREE_MASS(ClinicalUnit.KILOGRAM),
    INTRACELLULAR_WATER(ClinicalUnit.LITRE),
    EXTRACELLULAR_WATER(ClinicalUnit.LITRE),
    EXTRACELLULAR_WATER_RATIO(ClinicalUnit.RATIO),
    PROTEIN(ClinicalUnit.KILOGRAM),
    MINERALS(ClinicalUnit.KILOGRAM),
    VISCERAL_FAT_LEVEL(ClinicalUnit.LEVEL),
    SCORE(ClinicalUnit.SCORE),
    WAIST_HIP_RATIO(ClinicalUnit.RATIO),
    ;

    public val unit: String get() = clinicalUnit.code.value
}

public data class BodyMeasurement(
    public val metric: BodyMetric,
    public val value: BigDecimal,
    public val region: BodyRegion? = null,
) {
    init {
        require(region == null || metric == BodyMetric.SKELETAL_MUSCLE || metric == BodyMetric.FAT_MASS)
        require(value.signum() >= 0)
        if (metric == BodyMetric.FAT_PERCENT) require(value <= BigDecimal("100"))
        if (metric == BodyMetric.EXTRACELLULAR_WATER_RATIO) require(value <= BigDecimal.ONE)
    }

    public val quantity: Quantity
        get() = Quantity(value, metric.clinicalUnit.measurement)
}

/** Signed adjustments in kilograms are goals, separate from the observed panel. */
public data class BodyCompositionTargets(
    public val weightKg: BigDecimal? = null,
    public val weightChangeKg: BigDecimal? = null,
    public val fatChangeKg: BigDecimal? = null,
    public val muscleChangeKg: BigDecimal? = null,
) {
    init {
        require(listOfNotNull(weightKg, weightChangeKg, fatChangeKg, muscleChangeKg).isNotEmpty())
        require(weightKg == null || weightKg.signum() > 0)
    }
}

public class BodyComposition(
    id: BodyCompositionId = BodyCompositionId(),
    override val source: MeasurementSource,
    public val measurements: ImmutableList<BodyMeasurement>,
    public val targets: BodyCompositionTargets? = null,
) : AggregateRoot<BodyComposition>(id),
    HealthRecord {
    init {
        require(measurements.isNotEmpty() || targets != null)
        require(measurements.distinctBy { it.metric to it.region }.size == measurements.size)
    }

    /** The caller supplies verified terms including laterality for each regional measurement. */
    public fun panel(
        id: ObservationId = ObservationId(),
        code: CodeableConcept,
        term: (BodyMetric, BodyRegion?) -> CodeableConcept,
    ): Observation {
        check(measurements.isNotEmpty())
        val parts =
            measurements.map {
                ObservationComponent(term(it.metric, it.region), ObservationResult.Measured(it.quantity))
            }
        require(parts.distinctBy { it.code }.size == parts.size) { "Ambiguous body measurement terms" }
        return Observation(
            id,
            source.patientId,
            code,
            ObservationStatus.PRELIMINARY,
            components = ImmutableList(parts),
            measurement = source,
        )
    }
}
