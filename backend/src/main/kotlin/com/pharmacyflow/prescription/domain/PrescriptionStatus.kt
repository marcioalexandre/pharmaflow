package com.pharmacyflow.prescription.domain

import com.pharmacyflow.prescription.domain.exception.InvalidTransitionException

/** The allowed states of a prescription throughout the pharmacy workflow. */
enum class PrescriptionStatus {
    RECEIVED,
    PENDING_APPROVAL,
    APPROVED,
    PACKAGING,
    READY_FOR_PICKUP,
    CALLED,
    DELIVERED,
    REJECTED,
    OUT_OF_STOCK,
    ;

    /** Checks whether a requested transition follows the pharmacy workflow. */
    fun canTransitionTo(next: PrescriptionStatus): Boolean =
        when (this) {
            RECEIVED -> next == PENDING_APPROVAL || next == OUT_OF_STOCK
            PENDING_APPROVAL -> next == APPROVED || next == REJECTED
            APPROVED -> next == PACKAGING
            PACKAGING -> next == READY_FOR_PICKUP
            READY_FOR_PICKUP -> next == CALLED
            CALLED -> next == DELIVERED
            DELIVERED, REJECTED, OUT_OF_STOCK -> false
        }

    /** Returns the next status only when the transition is allowed. */
    fun transitionTo(next: PrescriptionStatus): PrescriptionStatus {
        if (!canTransitionTo(next)) throw InvalidTransitionException()
        return next
    }
}
