package us.myong.openhealth.domain.service

import us.myong.openhealth.domain.model.ClinicalTime
import us.myong.openhealth.domain.model.Code
import us.myong.openhealth.domain.model.Goal
import us.myong.openhealth.domain.model.GoalActivity
import us.myong.openhealth.domain.model.GoalProgress
import us.myong.openhealth.domain.model.GoalTarget
import us.myong.openhealth.domain.model.GoalTrend
import us.myong.openhealth.domain.model.HealthRecord
import us.myong.openhealth.domain.model.Id
import us.myong.openhealth.domain.model.NutritionIntake
import us.myong.openhealth.domain.model.Observation
import us.myong.openhealth.domain.model.ObservationResult
import us.myong.openhealth.domain.model.ObservationStatus
import us.myong.openhealth.domain.model.PersonalProfile
import us.myong.openhealth.domain.model.Quantity
import us.myong.openhealth.domain.model.SourceRecordKey
import us.myong.openhealth.domain.model.TargetValue
import us.myong.openhealth.domain.model.WorkoutSession
import us.myong.openhealth.domain.model.overlaps
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** Evaluate a single-target personal goal. The caller separately decides whether to recognize completion. */
public object PersonalGoals {
    private val hundred = BigDecimal("100")

    public fun numeric(
        profile: PersonalProfile,
        goal: Goal,
        baseline: Quantity,
        reading: Observation,
        previous: Observation? = null,
    ): GoalProgress {
        val target = target(profile, goal)
        val amount = requireNotNull((target.target as? TargetValue.Amount)?.quantity)
        require(amount.comparator == null && amount.unit != null)
        require(baseline.comparator == null && baseline.unit?.equivalentTo(amount.unit) == true)
        val current = reading.value(goal, target, amount)
        val date = reading.day()
        require(goal.start?.earliest?.isAfter(date) != true)
        val before =
            previous?.let {
                require(it.id != reading.id && it.day() <= date)
                val first = it.effective as? ClinicalTime.At
                val second = reading.effective as? ClinicalTime.At
                if (first != null && second != null) require(first.timestamp.isBefore(second.timestamp))
                it.value(goal, target, amount)
            }
        val range = amount.value - baseline.value
        val delta = current - baseline.value
        val reached =
            when (range.signum()) {
                -1 -> current <= amount.value
                1 -> current >= amount.value
                else -> current.compareTo(amount.value) == 0
            }
        val trend =
            when {
                before == null -> GoalTrend.UNKNOWN
                before.compareTo(current) == 0 -> GoalTrend.STABLE
                range.signum() == 0 ->
                    if ((current - amount.value).abs() < (before - amount.value).abs()) {
                        GoalTrend.IMPROVING
                    } else {
                        GoalTrend.DECLINING
                    }
                current.compareTo(before) == range.signum() -> GoalTrend.IMPROVING
                else -> GoalTrend.DECLINING
            }
        val percent =
            if (reached) {
                hundred
            } else if (range.signum() == 0) {
                BigDecimal.ZERO
            } else {
                ratio(delta, range)
            }
        return GoalProgress(profile.subject(), goal.id, target, date, current, percent, reached, trend)
    }

    public fun frequency(
        profile: PersonalProfile,
        goal: Goal,
        asOf: LocalDate,
        records: Collection<HealthRecord> = emptyList(),
        observations: Collection<Observation> = emptyList(),
    ): GoalProgress {
        val target = target(profile, goal)
        val frequency = requireNotNull(target.frequency)
        val start = frequency.periodStart(asOf)
        val dates = maxOf(start, goal.start?.earliest ?: start)..asOf
        require(records.all { it.source.patientId == goal.patientId })
        require(observations.all { it.patientId == goal.patientId })
        val tally = FrequencyTally(dates)
        when (frequency.activity) {
            GoalActivity.OBSERVATION -> {
                require(records.isEmpty())
                tally.addReadings(observations, target)
            }
            GoalActivity.WORKOUT -> {
                require(observations.isEmpty())
                for (record in records) {
                    if (record is WorkoutSession) tally.add(record.id, record.sourceKey, record.activityDate)
                }
            }
            GoalActivity.MEAL -> {
                require(observations.isEmpty())
                for (record in records) {
                    if (record !is NutritionIntake) continue
                    val meal = record.foods.isNotEmpty() || record.energyKcal != null
                    val key = if (meal || record.source.sampleId != null) record.sourceKey else null
                    tally.add(record.id, key, record.activityDate.takeIf { meal })
                }
            }
        }
        val count = tally.count
        val expected = (target.target as TargetValue.Count).number
        val value = BigDecimal(count)
        return GoalProgress(
            profile.subject(),
            goal.id,
            target,
            asOf,
            value,
            ratio(value, BigDecimal(expected)),
            count >= expected,
            GoalTrend.UNKNOWN,
        )
    }

    private fun FrequencyTally.addReadings(
        observations: Collection<Observation>,
        target: GoalTarget,
    ) {
        // All matched translations refer to the same target. This key is local to a single evaluation.
        val channel = target.measure.codings.firstOrNull()
        val metric = channel?.code ?: Code("observation")
        for (reading in observations) {
            val matches = reading.matches(target)
            val valued = reading.result.hasValue() || reading.components.any { it.result.hasValue() }
            val source = reading.measurement
            val key = if (matches) source?.key(metric, system = channel?.system) else null
            val day = if (matches && reading.isFinal() && valued) source?.localDate ?: reading.day() else null
            add(reading.id, key, day)
        }
    }

    /** Retain excluded records so a correction cannot be counted again in a different calendar period. */
    private class FrequencyTally(
        private val dates: ClosedRange<LocalDate>,
    ) {
        private data class Occurrence(
            val key: SourceRecordKey?,
            val day: LocalDate?,
        )

        private val byId = mutableMapOf<Id<*>, Occurrence>()
        private val bySource = mutableMapOf<SourceRecordKey, Occurrence>()
        var count: Int = 0
            private set

        fun add(
            id: Id<*>,
            key: SourceRecordKey?,
            date: LocalDate?,
        ) {
            val entry = Occurrence(key, date?.takeIf { it in dates })
            val local = byId.putIfAbsent(id, entry)
            val imported = key?.let { bySource.putIfAbsent(it, entry) }
            require(local == null || local == entry || (local.day == null && entry.day == null)) {
                "Reconcile conflicting versions of the same record before evaluating the goal"
            }
            require(imported == null || imported == entry) {
                "Reconcile conflicting dates or eligibility for the same source sample"
            }
            if (entry.day != null && local == null && imported == null) count++
        }
    }

    private fun ObservationResult?.hasValue(): Boolean = this != null && this !is ObservationResult.Absent

    private fun Observation.matches(target: GoalTarget): Boolean =
        code == target.measure || code.overlaps(target.measure)

    private fun target(
        profile: PersonalProfile,
        goal: Goal,
    ): GoalTarget {
        require(goal.patientId == profile.subject().patientId)
        return requireNotNull(goal.targets.singleOrNull()) { "Select a single personal target" }
    }

    private fun ratio(
        value: BigDecimal,
        range: BigDecimal,
    ): BigDecimal = (value * hundred).divide(range, 1, RoundingMode.HALF_UP).coerceIn(BigDecimal.ZERO, hundred)

    private fun Observation.value(
        goal: Goal,
        target: GoalTarget,
        amount: Quantity,
    ): BigDecimal {
        require(patientId == goal.patientId && isFinal())
        require(matches(target))
        val quantity = requireNotNull((result as? ObservationResult.Measured)?.quantity)
        require(quantity.comparator == null && quantity.unit?.equivalentTo(requireNotNull(amount.unit)) == true)
        return quantity.value
    }

    private fun Observation.isFinal(): Boolean =
        status in setOf(ObservationStatus.FINAL, ObservationStatus.CORRECTED, ObservationStatus.AMENDED) && hasFindings

    private fun Observation.day(): LocalDate =
        when (val time = effective) {
            is ClinicalTime.On -> time.date.earliest.also { require(time.date.day != null) }
            is ClinicalTime.At -> time.timestamp.toLocalDate()
            else -> throw IllegalArgumentException("A dated reading is required")
        }
}
