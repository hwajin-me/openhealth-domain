package us.myong.openhealth.domain.model

import java.time.LocalDate
import java.time.OffsetDateTime
import kotlin.reflect.KClass

/** Shared provenance and calendar policy for measurements, sleep, exercise and intake. */
public sealed interface HealthRecord {
    public val source: MeasurementSource

    public val activityDate: LocalDate get() = source.localDate

    public val sourceKey: SourceRecordKey
        get() =
            when (this) {
                is BodyComposition -> source.key(Code("body-composition"), BodyComposition::class)
                is SleepSession -> source.key(Code("sleep"), SleepSession::class)
                is WorkoutSession -> source.key(Code("workout"), WorkoutSession::class)
                is NutritionIntake -> source.key(Code("intake"), NutritionIntake::class)
                is ActivitySample -> source.key(metric.code, ActivitySample::class)
            }
}

/** An original sample retains its offset. Daily summaries have a separate identity. */
public data class MeasurementSource(
    public val provider: Namespace,
    public val patientId: PatientId,
    public val start: OffsetDateTime,
    public val end: OffsetDateTime? = null,
    public val deviceId: DeviceId? = null,
    public val sampleId: String? = null,
) {
    init {
        require(end == null || !end.isBefore(start))
        require(sampleId == null || sampleId.isNotBlank())
    }

    public val localDate: LocalDate get() = start.toLocalDate()

    public val timing: ClinicalTiming
        get() =
            if (end == null) ClinicalTime.At(start) else ClinicalPeriod(ClinicalTime.At(start), ClinicalTime.At(end))

    public fun window(): TimeWindow = TimeWindow(start, requireNotNull(end))

    public fun key(
        metric: Code,
        type: KClass<*> = Observation::class,
        system: Namespace? = null,
    ): SourceRecordKey =
        SourceRecordKey(
            provider,
            type,
            sampleId ?: start.toInstant().toString(),
            patientId,
            MeasurementChannel(metric, deviceId, sampleId != null, system),
        )
}

public data class MeasurementChannel(
    public val metric: Code,
    public val deviceId: DeviceId?,
    public val identifiedBySource: Boolean,
    public val system: Namespace? = null,
)

public data class MeasurementCoverage(
    public val first: OffsetDateTime,
    public val last: OffsetDateTime,
    public val firstLocalDate: LocalDate,
    public val lastLocalDate: LocalDate,
) {
    init {
        require(!last.isBefore(first) && lastLocalDate >= firstLocalDate)
    }
}
