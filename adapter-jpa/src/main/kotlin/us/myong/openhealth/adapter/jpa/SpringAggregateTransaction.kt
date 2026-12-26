package us.myong.openhealth.adapter.jpa

import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import us.myong.openhealth.domain.port.AggregateTransaction

/** All participating adapters must use this transaction manager. Discard modified snapshots after rollback. */
public class SpringAggregateTransaction(
    manager: PlatformTransactionManager,
) : AggregateTransaction {
    private val transactions = TransactionTemplate(manager)

    override fun <R : Any> execute(operation: () -> R): R = checkNotNull(transactions.execute { operation() })
}
