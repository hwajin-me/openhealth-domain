package us.myong.openhealth.domain.model

/** UCUM symbols are case sensitive. Original units outside this catalog remain on MeasurementUnit. */
public enum class ClinicalUnit(
    symbol: String,
) : BoundCode {
    PER_MINUTE("/min"),
    PERCENT("%"),
    CELSIUS("Cel"),
    FAHRENHEIT("[degF]"),
    MILLIMETRE_OF_MERCURY("mm[Hg]"),
    MILLIMETRE("mm"),
    CENTIMETRE("cm"),
    METRE("m"),
    SQUARE_MILLIMETRE("mm2"),
    SQUARE_CENTIMETRE("cm2"),
    CUBIC_MILLIMETRE("mm3"),
    CUBIC_CENTIMETRE("cm3"),
    MILLILITRE("mL"),
    LITRE("L"),
    GRAM("g"),
    KILOGRAM("kg"),
    KILOGRAM_PER_SQUARE_METRE("kg/m2"),
    KILOCALORIE("kcal"),
    KILOCALORIE_PER_DAY("kcal/d"),
    MILLIGRAM_PER_DECILITRE("mg/dL"),
    MILLIMOLE_PER_LITRE("mmol/L"),
    RATIO("{ratio}"),
    LEVEL("{level}"),
    SCORE("{score}"),
    ;

    override val code: Code = Code(symbol)
    public val measurement: MeasurementUnit = MeasurementUnit(symbol, code, MedicalCodeSystem.UCUM.namespace)

    public companion object {
        public fun from(unit: MeasurementUnit): ClinicalUnit? =
            if (unit.system == MedicalCodeSystem.UCUM.namespace) entries.find { it.code == unit.code } else null
    }
}
