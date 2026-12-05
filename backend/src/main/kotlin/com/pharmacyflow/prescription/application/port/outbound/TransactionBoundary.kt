package com.pharmacyflow.prescription.application.port.outbound

/** Executes one application operation in a shared database transaction. */
interface TransactionBoundary {
    fun <T : Any> execute(block: () -> T): T
}
