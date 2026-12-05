package com.pharmacyflow.messaging.application.port.outbound

import com.pharmacyflow.messaging.application.model.HandleWorkflowEvent

/** Atomically claims an event and creates a task when its state is still relevant. */
interface WorkflowInboxPort {
    fun consume(command: HandleWorkflowEvent)
}
