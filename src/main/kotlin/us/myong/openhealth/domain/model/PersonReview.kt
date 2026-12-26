package us.myong.openhealth.domain.model

import java.time.OffsetDateTime

public data class DirectoryActivityChanged<A : AggregateRoot<A>>(
    override val aggregateId: Id<A>,
    public val active: Boolean,
    public val context: ActionContext,
) : DomainEvent<A>

/** A short-lived comparison for one role. Values are kept out of the change event. */
public class PersonReview internal constructor(
    public val source: RecordVersion,
    public val target: RecordLink<*>,
    public val patientId: PatientId?,
    public val current: PersonDetails,
    public val proposed: PersonDetails,
    public val reviewedAt: OffsetDateTime,
    internal val profileActivation: Long?,
) {
    public val differences: ImmutableList<PersonField> = current.differences(proposed)
}

public data class PersonDetailsApplied<A : AggregateRoot<A>>(
    override val aggregateId: Id<A>,
    public val source: RecordVersion,
    public val fields: ImmutableList<PersonField>,
    public val context: ActionContext,
    public val reason: Code,
) : DomainEvent<A> {
    init {
        require(source.record.type == Person::class)
        require(fields.isNotEmpty() && fields.distinct().size == fields.size)
        context.requireHuman()
    }
}
