package com.pharmacyflow.prescription.domain

import com.pharmacyflow.prescription.domain.exception.InvalidPrescriptionException

/** A positive quantity of a known medication in a prescription. */
class PrescriptionItem private constructor(
    val medicationId: Long,
    val quantity: Int,
) {
    companion object {
        /** Constructs an item only when its medication identifier and quantity are valid. */
        fun create(
            medicationId: Long,
            quantity: Int,
        ): PrescriptionItem {
            if (medicationId <= 0 || quantity <= 0) throw InvalidPrescriptionException("A medication and positive quantity are required.")
            return PrescriptionItem(medicationId, quantity)
        }
    }
}
