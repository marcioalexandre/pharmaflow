package com.pharmacyflow.prescription.application.exception

/** Identifies a prescription or tracking token that does not exist. */
class PrescriptionNotFoundException : RuntimeException("Prescription not found.")
