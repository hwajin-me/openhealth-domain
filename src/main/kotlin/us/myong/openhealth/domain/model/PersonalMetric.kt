package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.OffsetDateTime

public typealias PersonalMetricId = Id<PersonalMetric>

/** Custom measurements use local terminology until an adapter supplies a verified clinical mapping. */
public class PersonalMetric(
    id: PersonalMetricId = PersonalMetricId(),
    profile: PersonalProfile,
    public val name: String,
    public val unit: MeasurementUnit,
) : AggregateRoot<PersonalMetric>(id) {
    public val subject: PersonalSubject = profile.subject()
    public val coding: Coding = Coding(Code(id.value), Namespace("urn:openhealth:personal-metric"), display = name)
    public var active: Boolean = true
        private set

    init {
        require(name.isNotBlank() && name.length <= 100)
    }

    public fun retire(profile: PersonalProfile) {
        profile.requireOwner(subject)
        active = false
    }

    public fun measure(
        profile: PersonalProfile,
        observationId: ObservationId = ObservationId(),
        value: BigDecimal,
        at: OffsetDateTime,
    ): Observation {
        profile.requireOwner(subject)
        check(active)
        return Observation(
            observationId,
            subject.patientId,
            CodeableConcept(immutableListOf(coding), name),
            ObservationStatus.PRELIMINARY,
            ObservationResult.Measured(Quantity(value, unit)),
            measurement = subject.manualSample(at, observationId.value),
        )
    }
}
