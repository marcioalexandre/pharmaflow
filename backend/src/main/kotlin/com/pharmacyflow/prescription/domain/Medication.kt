package com.pharmacyflow.prescription.domain

import com.pharmacyflow.prescription.domain.exception.InvalidPrescriptionException

/** Current stock for one medication, constrained to nonnegative dispensing units. */
class Medication private constructor(
    val id: Long,
    val availableStock: Int,
) {
    /** Returns the remaining stock after reserving a positive available quantity. */
    fun reserve(quantity: Int): Medication {
        if (quantity <= 0 || quantity > availableStock) throw InvalidPrescriptionException("The requested stock is unavailable.")
        return Medication(id, availableStock - quantity)
    }

    companion object {
        /** Reconstructs a valid medication stock value from storage. */
        fun restore(
            id: Long,
            availableStock: Int,
        ): Medication {
            require(id > 0 && availableStock >= 0)
            return Medication(id, availableStock)
        }
    }
}
