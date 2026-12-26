package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDate

public typealias DailyCheckInId = Id<DailyCheckIn>

public data class DailyEntry(
    public val weightKg: BigDecimal? = null,
    public val sleep: Duration? = null,
    public val mood: Int? = null,
    public val energy: Int? = null,
    public val notes: String? = null,
    public val tags: ImmutableList<Code> = immutableListOf(),
    public val symptoms: ImmutableList<SymptomEntry> = immutableListOf(),
) {
    init {
        require(
            weightKg != null ||
                sleep != null ||
                mood != null ||
                energy != null ||
                notes != null ||
                symptoms.isNotEmpty(),
        )
        require(symptoms.distinct().size == symptoms.size)
        require(weightKg == null || weightKg.signum() > 0)
        require(sleep == null || (!sleep.isNegative && sleep <= Duration.ofDays(1)))
        require(mood == null || mood in 1..5)
        require(energy == null || energy in 1..5)
        require(notes == null || notes.isNotBlank())
        require(tags.distinct().size == tags.size)
    }
}

/** A member may check in before linking a chart. The entry date has no invented measurement time. */
public class DailyCheckIn(
    id: DailyCheckInId = DailyCheckInId(),
    profile: PersonalProfile,
    public val date: LocalDate,
    entry: DailyEntry,
) : AggregateRoot<DailyCheckIn>(id) {
    public val memberId: MemberId = profile.memberId
    public var entry: DailyEntry = entry
        private set

    init {
        check(profile.active)
    }

    public fun amend(
        profile: PersonalProfile,
        replacement: DailyEntry,
    ) {
        profile.requireMember(memberId)
        entry = replacement
    }

    public fun weightObservation(
        profile: PersonalProfile,
        observationId: ObservationId = ObservationId(),
        term: CodeableConcept = LoincTerm.L29463_7.concept(),
    ): Observation {
        profile.requireMember(memberId)
        val weight = BodyMeasurement(BodyMetric.WEIGHT, checkNotNull(entry.weightKg))
        return Observation(
            observationId,
            profile.subject().patientId,
            term,
            ObservationStatus.PRELIMINARY,
            ObservationResult.Measured(weight.quantity),
            effective = ClinicalTime.On(ClinicalDate(date.year, date.monthValue, date.dayOfMonth)),
        )
    }
}
