package us.myong.openhealth.domain.model

/** Counts are interval increments. Daily totals and overlapping samples must be reconciled before addition. */
public typealias ActivitySampleId = Id<ActivitySample>

public enum class ActivityMetric(
    public val code: Code,
) {
    STEPS(Code("steps")),
    FLIGHTS_CLIMBED(Code("flights-climbed")),
}

public class ActivitySample(
    id: ActivitySampleId = ActivitySampleId(),
    override val source: MeasurementSource,
    public val metric: ActivityMetric,
    public val count: Long,
) : AggregateRoot<ActivitySample>(id),
    HealthRecord {
    public val interval: TimeWindow = source.window()

    init {
        require(count >= 0)
        val end = interval.end
        require(
            end.toLocalDate() == activityDate ||
                (end.toLocalDate() == activityDate.plusDays(1) && end.toLocalTime() == java.time.LocalTime.MIDNIGHT),
        ) {
            "Split cross-day counts at the source calendar boundary"
        }
    }
}
