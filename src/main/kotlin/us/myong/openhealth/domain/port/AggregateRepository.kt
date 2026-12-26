package us.myong.openhealth.domain.port

import us.myong.openhealth.domain.model.AggregateRoot
import us.myong.openhealth.domain.model.DomainEvent
import us.myong.openhealth.domain.model.Id

/** The repository version belongs to a stored snapshot, independently of clinical record revisions. */
public data class Versioned<A : AggregateRoot<A>>(
    public val aggregate: A,
    public val version: Long,
) {
    init {
        require(version >= 0)
    }
}

public interface AggregateRepository<A : AggregateRoot<A>> {
    public fun find(id: Id<A>): Versioned<A>?

    public fun insert(aggregate: A): Versioned<A>

    public fun update(snapshot: Versioned<A>): Versioned<A>
}

/** Append in the same transaction as the aggregate. Delivery to external subscribers happens after commit. */
public fun interface EventOutbox<A : AggregateRoot<A>> {
    public fun append(
        id: Id<A>,
        version: Long,
        events: List<DomainEvent<A>>,
    )
}
