package com.pharmacyflow.prescription.domain.exception

/** Identifies input or inventory values that violate a prescription domain invariant. */
class InvalidPrescriptionException(
    message: String,
) : RuntimeException(message)
