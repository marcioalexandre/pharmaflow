package com.pharmacyflow.messaging.application.model

import java.util.UUID

/** A transport-independent command for a workflow task deduplicated per consumer and event. */
data class HandleWorkflowEvent(
    val consumer: String,
    val eventId: UUID,
    val prescriptionId: UUID,
    val eventType: String,
    val expectedState: String,
    val taskType: String,
)
