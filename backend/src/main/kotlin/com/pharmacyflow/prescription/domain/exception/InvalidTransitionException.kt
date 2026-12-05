package com.pharmacyflow.prescription.domain.exception

/** Identifies an attempt to move a prescription through an invalid state transition. */
class InvalidTransitionException : RuntimeException("This prescription cannot move to the requested state.")
