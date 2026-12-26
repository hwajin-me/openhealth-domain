package us.myong.openhealth.domain.model

import java.time.DayOfWeek
import java.time.ZoneId

public enum class AvailabilityStatus { OPEN, CLOSED, UNSPECIFIED }

public data class AvailabilityChanged<A : AggregateRoot<A>>(
    override val aggregateId: Id<A>,
    public val context: ActionContext,
) : DomainEvent<A>

public data class ServiceClosure(
    public val during: TimeWindow,
    public val description: String,
) {
    init {
        require(description.isNotBlank())
    }
}

/** Weekly local operating times and absolute exceptions. A visit must fit without crossing a gap. */
public data class CareAvailability(
    public val hours: ImmutableList<OpeningHours> = immutableListOf(),
    public val allDay: ImmutableList<DayOfWeek> = immutableListOf(),
    public val closures: ImmutableList<ServiceClosure> = immutableListOf(),
) {
    init {
        require(allDay.distinct().size == allDay.size)
        require(hours.none { interval -> interval.days.any { it in allDay } })
    }

    public fun during(
        window: TimeWindow,
        zone: ZoneId,
    ): AvailabilityStatus {
        if (closures.any { it.during.overlaps(window) }) return AvailabilityStatus.CLOSED
        if (hours.isEmpty() && allDay.isEmpty()) return AvailabilityStatus.UNSPECIFIED
        if (allDay.size == 7) return AvailabilityStatus.OPEN
        var covered = window.start.toInstant()
        val end = window.end.toInstant()
        val ordered = hours.sortedBy { it.opens }
        while (covered < end) {
            val day = covered.atZone(zone).toLocalDate()
            val midnight = day.plusDays(1).atStartOfDay(zone).toInstant()
            if (day.dayOfWeek in allDay) {
                covered = midnight
            } else {
                for (range in ordered) {
                    if (day.dayOfWeek !in range.days) continue
                    val start = day.atTime(range.opens).atZone(zone).toInstant()
                    if (start > covered) break
                    val close =
                        day
                            .atTime(range.closes)
                            .atZone(zone)
                            .withLaterOffsetAtOverlap()
                            .toInstant()
                    if (close > covered) covered = close
                }
                if (covered < minOf(end, midnight)) return AvailabilityStatus.CLOSED
            }
        }
        return AvailabilityStatus.OPEN
    }
}
