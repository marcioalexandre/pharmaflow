package com.pharmacyflow.messaging.application.usecase

import com.pharmacyflow.messaging.application.model.HandleWorkflowEvent
import com.pharmacyflow.messaging.application.port.outbound.WorkflowInboxPort

/** Handles a validated workflow message through the transactional inbox port. */
class WorkflowEventHandler(
    private val inbox: WorkflowInboxPort,
) {
    /** Delegates deduplication and task persistence as one atomic operation. */
    fun handle(command: HandleWorkflowEvent) = inbox.consume(command)
}
