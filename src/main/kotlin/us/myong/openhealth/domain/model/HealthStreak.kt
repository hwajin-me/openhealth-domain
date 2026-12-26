package us.myong.openhealth.domain.model

import java.time.LocalDate

/** Recomputing from calendar days handles backfills, corrections and duplicate deliveries. */
@ConsistentCopyVisibility
public data class HealthStreak private constructor(
    public val memberId: MemberId,
    public val current: Int,
    public val longest: Int,
    public val lastActive: LocalDate?,
) {
    public companion object {
        public fun checkIns(
            profile: PersonalProfile,
            entries: Collection<DailyCheckIn>,
            asOf: LocalDate,
        ): HealthStreak {
            check(profile.active)
            require(entries.all { it.memberId == profile.memberId })
            val dates = entries.map { it.date }.filter { it <= asOf }.toSortedSet()
            var current = 0
            var longest = 0
            var last: LocalDate? = null
            for (date in dates) {
                current = if (last?.plusDays(1) == date) current + 1 else 1
                longest = maxOf(current, longest)
                last = date
            }
            if (last != null && asOf.toEpochDay() - last.toEpochDay() > 1) current = 0
            return HealthStreak(profile.memberId, current, longest, last)
        }
    }
}
