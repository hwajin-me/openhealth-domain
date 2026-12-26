package us.myong.openhealth.adapter.jpa

import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.transaction.support.TransactionTemplate
import us.myong.openhealth.domain.model.AggregateRoot
import us.myong.openhealth.domain.model.DomainEvent
import us.myong.openhealth.domain.model.Id
import us.myong.openhealth.domain.model.ImmutableList
import us.myong.openhealth.domain.port.AggregateRepository
import us.myong.openhealth.domain.port.EventOutbox
import us.myong.openhealth.domain.port.PageRequest
import us.myong.openhealth.domain.port.PageResult
import us.myong.openhealth.domain.port.Versioned

public class SpringDataAggregateAdapter<A : AggregateRoot<A>, E : AggregateEntity>(
    private val rows: JpaAggregateRepository<E>,
    private val mapper: AggregateMapper<A, E>,
    private val outbox: EventOutbox<A>,
    manager: PlatformTransactionManager,
) : AggregateRepository<A> {
    private val transactions = TransactionTemplate(manager)

    override fun find(id: Id<A>): Versioned<A>? =
        transactions.execute {
            val entity = rows.findById(id.value).orElse(null) ?: return@execute null
            check(entity.id == id.value)
            restore(entity)
        }

    /** The supplied query must filter the count and content identically and use a stable order. */
    public fun findPage(
        request: PageRequest,
        query: (Pageable) -> Page<E>,
    ): PageResult<Versioned<A>> {
        require(request.offset <= Int.MAX_VALUE) { "Offset exceeds the JPA query range" }
        val pageable = Pageable.ofSize(request.size).withPage(request.number - 1)
        return checkNotNull(
            transactions.execute {
                val page = query(pageable)
                check(
                    page.pageable.isPaged &&
                        page.number == pageable.pageNumber &&
                        page.size == request.size &&
                        page.pageable.offset == request.offset,
                ) { "Query did not honor the requested page" }
                PageResult(request, ImmutableList(page.content.map(::restore)), page.totalElements)
            },
        )
    }

    internal fun restore(entity: E): Versioned<A> {
        val root = mapper.restore(entity)
        check(root.id.value == entity.id && root.pendingEvents.isEmpty()) { "Invalid restored aggregate" }
        return Versioned(root, checkNotNull(entity.version))
    }

    override fun insert(aggregate: A): Versioned<A> = write(aggregate, null)

    override fun update(snapshot: Versioned<A>): Versioned<A> = write(snapshot.aggregate, snapshot.version)

    private fun write(
        root: A,
        expected: Long?,
    ): Versioned<A> =
        checkNotNull(
            transactions.execute {
                val changes = unstagedEvents(root)
                val entity =
                    if (expected == null) {
                        mapper.create(root)
                    } else {
                        val current = rows.findById(root.id.value).orElse(null)
                        if (current == null || current.version != expected) {
                            throw OptimisticLockingFailureException("Missing or stale aggregate")
                        }
                        mapper.update(root, current, changes)
                        current
                    }
                check(entity.id == root.id.value && entity.version == expected) { "Mapper changed identity or version" }
                val saved = rows.saveAndFlush(entity)
                val version = checkNotNull(saved.version)
                if (changes.isNotEmpty()) {
                    outbox.append(root.id, version, changes)
                    TransactionSynchronizationManager.registerSynchronization(Acknowledgement(root, changes))
                }
                Versioned(root, version)
            },
        )

    private fun unstagedEvents(root: A): List<DomainEvent<A>> {
        val pending = root.pendingEvents
        if (pending.isEmpty()) return emptyList()
        val staged =
            TransactionSynchronizationManager
                .getSynchronizations()
                .filterIsInstance<Acknowledgement<*>>()
                .filter { it.root === root }
                .sumOf { it.events.size }
        return if (staged == 0) pending else ImmutableList(pending.subList(staged, pending.size))
    }

    private class Acknowledgement<A : AggregateRoot<A>>(
        val root: A,
        val events: List<DomainEvent<A>>,
    ) : TransactionSynchronization {
        override fun afterCommit() {
            root.acknowledge(events)
        }
    }
}
