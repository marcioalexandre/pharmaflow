package com.pharmacyflow.prescription.domain

/** A prescription's state, reconstructed without exposing arbitrary state mutation. */
class Prescription private constructor(
    val status: PrescriptionStatus,
) {
    /** Produces a new prescription state after enforcing the transition rules. */
    fun transitionTo(next: PrescriptionStatus): Prescription = Prescription(status.transitionTo(next))

    companion object {
        /** Reconstructs a prescription state previously committed to storage. */
        fun restore(status: PrescriptionStatus): Prescription = Prescription(status)
    }
}
