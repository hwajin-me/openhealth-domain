package us.myong.openhealth.adapter.jpa

import jakarta.persistence.Column
import jakarta.persistence.Id
import jakarta.persistence.MappedSuperclass
import jakarta.persistence.Version
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.repository.NoRepositoryBean
import us.myong.openhealth.domain.model.AggregateRoot
import us.myong.openhealth.domain.model.DomainEvent

/** Spring Data detects a new row by the nullable version even when its ID is assigned by the domain. */
@MappedSuperclass
public abstract class AggregateEntity protected constructor(
    id: String,
) {
    protected constructor() : this("")

    @field:Id
    @field:Column(nullable = false, updatable = false)
    public open var id: String = id
        protected set

    @field:Version
    public open var version: Long? = null
        protected set
}

@NoRepositoryBean
public interface JpaAggregateRepository<E : AggregateEntity> : JpaRepository<E, String>

/** Mapping belongs to the adapter. Updates must preserve the managed instance, primary key and version. */
public interface AggregateMapper<A : AggregateRoot<A>, E : AggregateEntity> {
    public fun create(aggregate: A): E

    public fun update(
        aggregate: A,
        entity: E,
    )

    /** Only events that have not yet been staged in the surrounding transaction are supplied. */
    public fun update(
        aggregate: A,
        entity: E,
        changes: List<DomainEvent<A>>,
    ): Unit = update(aggregate, entity)

    public fun restore(entity: E): A
}
