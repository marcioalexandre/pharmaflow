package com.pharmacyflow.prescription.application.exception

/** Identifies reuse of an idempotency key with a different normalized request. */
class IdempotencyConflictException : RuntimeException("This idempotency key was already used for a different request.")
