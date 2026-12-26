package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** A projection of already reconciled records. A missing measurement never contributes a fabricated zero. */
@ConsistentCopyVisibility
public data class DailyHealthSummary private constructor(
    public val patientId: PatientId,
    public val date: LocalDate,
    public val bodyMeasurements: Int,
    public val workoutCount: Int,
    public val activeDuration: Duration?,
    public val sleepDuration: Duration?,
    public val waterMl: BigDecimal?,
    public val energyConsumedKcal: BigDecimal?,
    public val activeEnergyKcal: BigDecimal?,
    public val steps: Long?,
    public val flightsClimbed: Long?,
) {
    public companion object {
        public fun from(
            patientId: PatientId,
            date: LocalDate,
            records: Collection<HealthRecord>,
        ): DailyHealthSummary {
            require(records.all { it.source.patientId == patientId })
            val (day, others) = records.partition { it.activityDate == date }
            val identities = day.toSet()
            val keys = day.mapTo(mutableSetOf()) { it.sourceKey }
            require(identities.size == day.size && keys.size == day.size) { "Reconcile duplicate samples first" }
            require(others.none { it in identities || it.sourceKey in keys }) {
                "A record cannot contribute to two calendar days"
            }
            val sleep = day.filterIsInstance<SleepSession>()
            val intake = day.filterIsInstance<NutritionIntake>()
            val workouts = day.filterIsInstance<WorkoutSession>()
            val activity = day.filterIsInstance<ActivitySample>().groupBy { it.metric }
            if (sleep.isNotEmpty()) checkIntervals(records.filterIsInstance<SleepSession>(), date)
            if (workouts.isNotEmpty()) checkIntervals(records.filterIsInstance<WorkoutSession>(), date)

            fun count(metric: ActivityMetric): Long? {
                val samples = activity[metric] ?: return null
                checkIntervals(records.filterIsInstance<ActivitySample>().filter { it.metric == metric }, date)
                return samples.fold(0L) { total, sample -> Math.addExact(total, sample.count) }
            }
            return DailyHealthSummary(
                patientId,
                date,
                day.count { it is BodyComposition && it.measurements.isNotEmpty() },
                workouts.size,
                workouts.mapNotNull { it.active }.reduceOrNull(Duration::plus),
                sleep.filter { it.stages.isNotEmpty() }.map { it.asleep }.reduceOrNull(Duration::plus),
                intake.mapNotNull { it.waterMl }.reduceOrNull(BigDecimal::add),
                intake.mapNotNull { it.energyKcal }.reduceOrNull(BigDecimal::add),
                workouts.mapNotNull { it.activeEnergyKcal }.reduceOrNull(BigDecimal::add),
                count(ActivityMetric.STEPS),
                count(ActivityMetric.FLIGHTS_CLIMBED),
            )
        }

        /** Check absolute overlaps involving the requested day, including samples with a different local offset. */
        private fun checkIntervals(
            records: List<HealthRecord>,
            date: LocalDate,
        ) {
            var latestEnd = Instant.MIN
            var selectedEnd = Instant.MIN
            for (record in records.sortedBy { it.source.start.toInstant() }) {
                val selected = record.activityDate == date
                val previousEnd = if (selected) latestEnd else selectedEnd
                require(record.source.start.toInstant() >= previousEnd) { "Reconcile overlapping health records" }
                val end = requireNotNull(record.source.end).toInstant()
                latestEnd = maxOf(latestEnd, end)
                if (selected) selectedEnd = end
            }
        }
    }
}
