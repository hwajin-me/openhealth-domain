package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime

public typealias HydrationPlanId = Id<HydrationPlan>

public data class WaterContainer(
    public val key: Code,
    public val name: String,
    public val volumeMl: Int,
) {
    init {
        require(name.isNotBlank() && volumeMl > 0)
    }
}

public data class WaterGoal(
    public val effective: LocalDate,
    public val dailyMl: Int,
) {
    init {
        require(dailyMl > 0)
    }
}

/** Drinking creates ordinary nutrition records, so summaries never need a second water ledger. */
public class HydrationPlan(
    id: HydrationPlanId = HydrationPlanId(),
    profile: PersonalProfile,
) : AggregateRoot<HydrationPlan>(id) {
    public val subject: PersonalSubject = profile.subject()
    public var containers: ImmutableList<WaterContainer> = immutableListOf()
        private set
    public var defaultContainer: Code? = null
        private set
    public var goals: ImmutableList<WaterGoal> = immutableListOf()
        private set

    public fun addContainer(
        profile: PersonalProfile,
        container: WaterContainer,
        preferred: Boolean = false,
    ) {
        profile.requireOwner(subject)
        require(containers.none { it.key == container.key })
        containers = ImmutableList(containers + container)
        if (preferred) defaultContainer = container.key
    }

    public fun setGoal(
        profile: PersonalProfile,
        goal: WaterGoal,
    ) {
        profile.requireOwner(subject)
        goals = ImmutableList((goals.filterNot { it.effective == goal.effective } + goal).sortedBy { it.effective })
    }

    public fun goalOn(date: LocalDate): WaterGoal? = goals.lastOrNull { it.effective <= date }

    public fun drink(
        profile: PersonalProfile,
        intakeId: NutritionIntakeId = NutritionIntakeId(),
        at: OffsetDateTime,
        container: Code? = defaultContainer,
        volumeMl: Int? = null,
    ): NutritionIntake {
        profile.requireOwner(subject)
        val preset = container?.let { key -> requireNotNull(containers.find { it.key == key }) }
        val amount = requireNotNull(volumeMl ?: preset?.volumeMl)
        require(amount > 0)
        return NutritionIntake(
            intakeId,
            subject.manualSample(at, intakeId.value),
            waterMl = BigDecimal(amount),
            waterContainer = preset,
        )
    }
}
