package us.myong.openhealth.domain.model

import java.time.Duration

public typealias SleepSessionId = Id<SleepSession>

public enum class SleepStage { AWAKE, ASLEEP, CORE, DEEP, REM }

public data class SleepInterval(
    public val window: TimeWindow,
    public val stage: SleepStage,
)

/** The recording window includes time in bed. Gaps are unclassified, never counted as sleep or wake. */
public class SleepSession(
    id: SleepSessionId = SleepSessionId(),
    override val source: MeasurementSource,
    stages: ImmutableList<SleepInterval>,
) : AggregateRoot<SleepSession>(id),
    HealthRecord {
    override val activityDate: java.time.LocalDate get() = inBed.end.toLocalDate()

    public val inBed: TimeWindow = source.window()
    public val stages: ImmutableList<SleepInterval> = ImmutableList(stages.sortedBy { it.window.start.toInstant() })

    init {
        require(this.stages.all { inBed.contains(it.window) })
        require(this.stages.zipWithNext().none { (a, b) -> a.window.overlaps(b.window) })
    }

    public fun duration(stage: SleepStage): Duration =
        stages.filter { it.stage == stage }.fold(Duration.ZERO) { sum, entry -> sum + entry.window.duration }

    public val asleep: Duration
        get() =
            stages.filter { it.stage != SleepStage.AWAKE }.fold(Duration.ZERO) { sum, it -> sum + it.window.duration }

    public val unclassified: Duration get() = inBed.duration - asleep - duration(SleepStage.AWAKE)
}
