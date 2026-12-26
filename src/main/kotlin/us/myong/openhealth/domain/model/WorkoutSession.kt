package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.Duration
import java.time.OffsetDateTime

public typealias WorkoutSessionId = Id<WorkoutSession>

public data class WorkoutSet(
    public val exercise: CodeableConcept,
    public val repetitions: Int,
    public val loadKg: BigDecimal? = null,
    public val kind: Code? = null,
) {
    init {
        require(repetitions > 0 && (loadKg == null || loadKg.signum() >= 0))
    }
}

public data class RoutePoint(
    public val measuredAt: OffsetDateTime,
    public val latitude: BigDecimal,
    public val longitude: BigDecimal,
    public val elevationMetres: BigDecimal? = null,
) {
    init {
        require(latitude.abs() <= BigDecimal("90") && longitude.abs() <= BigDecimal("180"))
    }
}

public class WorkoutSession(
    id: WorkoutSessionId = WorkoutSessionId(),
    override val source: MeasurementSource,
    public val exercise: CodeableConcept,
    public val sets: ImmutableList<WorkoutSet> = immutableListOf(),
    public val route: ImmutableList<RoutePoint> = immutableListOf(),
    public val active: Duration? = null,
    public val distanceMetres: BigDecimal? = null,
    public val activeEnergyKcal: BigDecimal? = null,
) : AggregateRoot<WorkoutSession>(id),
    HealthRecord {
    init {
        val window = source.window()
        require(active == null || (!active.isNegative && active <= window.duration))
        require(distanceMetres == null || distanceMetres.signum() >= 0)
        require(activeEnergyKcal == null || activeEnergyKcal.signum() >= 0)
        var previous = window.start
        for (point in route) {
            require(!point.measuredAt.isBefore(previous) && !point.measuredAt.isAfter(window.end))
            previous = point.measuredAt
        }
    }
}
