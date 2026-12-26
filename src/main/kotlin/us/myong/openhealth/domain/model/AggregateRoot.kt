package us.myong.openhealth.domain.model

/** Identity is stable across edits and reloads. Different record types never compare equal. */
public abstract class AggregateRoot<A : AggregateRoot<A>> protected constructor(
    public val id: Id<A>,
) {
    private val pending = ArrayDeque<DomainEvent<A>>()
    private var snapshot: ImmutableList<DomainEvent<A>>? = null

    /** Readers retain a stable prefix while the aggregate continues recording new events. */
    public val pendingEvents: ImmutableList<DomainEvent<A>>
        get() = snapshot ?: ImmutableList(pending).also { snapshot = it }

    protected fun <E : DomainEvent<A>> record(event: E): E {
        require(event.aggregateId == id) { "Event belongs to another aggregate" }
        pending.addLast(event)
        snapshot = null
        return event
    }

    /** An adapter acknowledges the exact persisted prefix only after its transaction has committed. */
    public fun acknowledge(events: List<DomainEvent<A>>) {
        require(events.size <= pending.size && events.indices.all { pending[it] === events[it] })
        if (events.isEmpty()) return
        repeat(events.size) { pending.removeFirst() }
        snapshot = null
    }

    final override fun equals(other: Any?): Boolean =
        other is AggregateRoot<*> && javaClass == other.javaClass && id == other.id

    final override fun hashCode(): Int = 31 * javaClass.hashCode() + id.hashCode()
}

public interface DomainEvent<A : AggregateRoot<A>> {
    public val aggregateId: Id<A>
}

public fun <A : AggregateRoot<A>> A.reference(): RecordLink<A> = RecordLink(javaClass.kotlin, id)
