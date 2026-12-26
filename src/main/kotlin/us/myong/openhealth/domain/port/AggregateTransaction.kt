package us.myong.openhealth.domain.port

/** One application operation may persist several versioned roots and their events together. */
public interface AggregateTransaction {
    public fun <R : Any> execute(operation: () -> R): R
}
