package com.pharmacyflow.prescription.domain

import com.pharmacyflow.prescription.domain.exception.InvalidPrescriptionException

/** A medication and positive quantity requested for a prescription. */
class PrescriptionLine(
    val medicationId: Long,
    val quantity: Int,
) {
    init {
        if (medicationId <= 0 || quantity <= 0) throw InvalidPrescriptionException("A medication and positive quantity are required.")
    }
}
