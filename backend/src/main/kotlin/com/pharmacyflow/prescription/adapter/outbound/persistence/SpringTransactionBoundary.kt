package com.pharmacyflow.prescription.adapter.outbound.persistence

import com.pharmacyflow.prescription.application.port.outbound.TransactionBoundary
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate

/** Bridges application-owned transaction boundaries to the shared Spring transaction manager. */
@Component
class SpringTransactionBoundary(
    private val transactionTemplate: TransactionTemplate,
) : TransactionBoundary {
    /** Runs the operation in one transaction and propagates failures for rollback. */
    override fun <T : Any> execute(block: () -> T): T = transactionTemplate.execute { block() } ?: error("Transaction returned no result")
}
