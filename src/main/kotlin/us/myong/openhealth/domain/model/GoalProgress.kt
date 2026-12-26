package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.LocalDate

public enum class GoalInterval { DAY, WEEK, MONTH }

public enum class GoalActivity { OBSERVATION, WORKOUT, MEAL }

public data class GoalFrequency(
    public val activity: GoalActivity,
    public val interval: GoalInterval,
) {
    public fun periodStart(date: LocalDate): LocalDate =
        when (interval) {
            GoalInterval.DAY -> date
            GoalInterval.WEEK -> date.minusDays(date.dayOfWeek.value - 1L)
            GoalInterval.MONTH -> date.withDayOfMonth(1)
        }
}

public enum class GoalTrend { IMPROVING, STABLE, DECLINING, UNKNOWN }

/** The rounded percentage is for presentation. Completion uses the exact measured values. */
@ConsistentCopyVisibility
public data class GoalProgress internal constructor(
    public val subject: PersonalSubject,
    public val goalId: GoalId,
    public val target: GoalTarget,
    public val date: LocalDate,
    public val current: BigDecimal,
    public val percentage: BigDecimal,
    public val reached: Boolean,
    public val trend: GoalTrend,
) {
    init {
        require(percentage >= BigDecimal.ZERO && percentage <= BigDecimal("100"))
    }
}

public data class PersonalGoalAchieved(
    override val aggregateId: GoalId,
    public val progress: GoalProgress,
) : DomainEvent<Goal> {
    init {
        require(aggregateId == progress.goalId && progress.reached)
    }
}
