package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.OffsetDateTime

/** Scalar readings have explicit units. Blood pressure is an observation with two required component slots. */
public enum class VitalSign(
    public val term: LoincTerm,
    public val unit: ClinicalUnit,
) {
    RESPIRATORY_RATE(LoincTerm.L9279_1, ClinicalUnit.PER_MINUTE),
    HEART_RATE(LoincTerm.L8867_4, ClinicalUnit.PER_MINUTE),
    OXYGEN_SATURATION(LoincTerm.L2708_6, ClinicalUnit.PERCENT),
    BODY_TEMPERATURE(LoincTerm.L8310_5, ClinicalUnit.CELSIUS),
    HEIGHT(LoincTerm.L8302_2, ClinicalUnit.CENTIMETRE),
    WEIGHT(LoincTerm.L29463_7, ClinicalUnit.KILOGRAM),
    HEAD_CIRCUMFERENCE(LoincTerm.L9843_4, ClinicalUnit.CENTIMETRE),
    BODY_MASS_INDEX(LoincTerm.L39156_5, ClinicalUnit.KILOGRAM_PER_SQUARE_METRE),
}

public sealed interface VitalReading {
    public val term: LoincTerm

    public data class Scalar(
        public val kind: VitalSign,
        public val value: BigDecimal,
        public val unit: ClinicalUnit = kind.unit,
    ) : VitalReading {
        override val term: LoincTerm get() = kind.term

        init {
            require(unit == kind.unit || (kind == VitalSign.BODY_TEMPERATURE && unit == ClinicalUnit.FAHRENHEIT))
            when (kind) {
                VitalSign.OXYGEN_SATURATION -> require(value in BigDecimal.ZERO..BigDecimal("100"))
                VitalSign.RESPIRATORY_RATE, VitalSign.HEART_RATE -> require(value.signum() >= 0)
                VitalSign.BODY_TEMPERATURE -> Unit
                else -> require(value.signum() > 0)
            }
        }
    }

    public data class BloodPressure(
        public val systolic: BigDecimal?,
        public val diastolic: BigDecimal?,
        public val absentReason: CodeableConcept? = null,
        public val mean: BigDecimal? = null,
    ) : VitalReading {
        override val term: LoincTerm get() = LoincTerm.L85354_9

        init {
            require(systolic != null || diastolic != null)
            require((systolic == null || diastolic == null) == (absentReason != null))
            require(listOfNotNull(systolic, diastolic, mean).all { it.signum() >= 0 })
        }

        internal fun components(): ImmutableList<ObservationComponent> {
            fun component(
                term: LoincTerm,
                value: BigDecimal?,
            ): ObservationComponent {
                val result =
                    if (value == null) {
                        ObservationResult.Absent(requireNotNull(absentReason))
                    } else {
                        ObservationResult.Measured(Quantity(value, ClinicalUnit.MILLIMETRE_OF_MERCURY.measurement))
                    }
                return ObservationComponent(term.concept(), result)
            }
            return ImmutableList(
                listOfNotNull(
                    component(LoincTerm.L8480_6, systolic),
                    component(LoincTerm.L8462_4, diastolic),
                    mean?.let { component(LoincTerm.L8478_0, it) },
                ),
            )
        }
    }

    public fun manual(
        profile: PersonalProfile,
        at: OffsetDateTime,
        id: ObservationId = ObservationId(),
    ): Observation = observation(profile, profile.subject().manualSample(at, id.value), id)

    public fun observation(
        profile: PersonalProfile,
        source: MeasurementSource,
        id: ObservationId = ObservationId(),
    ): Observation {
        require(profile.subject().patientId == source.patientId)
        val category = MedicalCodeSystem.HL7_OBSERVATION_CATEGORY.coding(Code("vital-signs"))
        return Observation(
            id,
            source.patientId,
            term.concept(),
            ObservationStatus.PRELIMINARY,
            result = (this as? Scalar)?.let { ObservationResult.Measured(Quantity(it.value, it.unit.measurement)) },
            components = (this as? BloodPressure)?.components() ?: immutableListOf(),
            categories = immutableListOf(CodeableConcept(immutableListOf(category))),
            measurement = source,
        )
    }
}
