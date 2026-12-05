package com.pharmacyflow.messaging

import java.time.Instant
import java.util.UUID

/** Immutable transport envelope for a durable prescription workflow event. */
data class WorkflowEvent(
    val eventId: UUID,
    val prescriptionId: UUID,
    val eventType: String,
    val occurredAt: Instant,
    val schemaVersion: Int,
)

/** A pending event selected for one bounded relay attempt. */
data class PendingEvent(
    val eventId: UUID,
    val eventType: String,
    val payload: String,
    val attempts: Int,
)
