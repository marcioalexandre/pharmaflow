package com.pharmacyflow.prescription.application.usecase

import com.pharmacyflow.prescription.application.model.PrescriptionResult
import com.pharmacyflow.prescription.application.model.TaskType
import com.pharmacyflow.prescription.application.model.WorkflowAction
import com.pharmacyflow.prescription.application.port.outbound.PrescriptionWorkflowPort
import com.pharmacyflow.prescription.application.port.outbound.TransactionBoundary
import com.pharmacyflow.prescription.domain.Prescription
import com.pharmacyflow.prescription.domain.exception.InvalidTransitionException
import java.util.UUID

/** Provides use cases for the documented pharmacy workflow. */
class PrescriptionWorkflowService(
    private val port: PrescriptionWorkflowPort,
    private val transactions: TransactionBoundary,
) {
    /** Applies a task-gated action in one transaction. */
    fun apply(
        id: UUID,
        action: WorkflowAction,
    ): PrescriptionResult =
        transactions.execute {
            val current = port.lockStatus(id)
            if (current != action.expected) throw InvalidTransitionException()
            Prescription.restore(current).transitionTo(action.next)
            val task = port.lockOpenTask(id, action.task) ?: throw InvalidTransitionException()
            if (action == WorkflowAction.REJECT) port.releaseStock(id)
            if (action.completeTask) port.completeTask(task)
            port.updateStatus(id, action.next)
            action.eventType?.let { port.appendEvent(id, it) }
            port.prescription(id)
        }

    /** Returns the current medication catalog. */
    fun catalog() = port.catalog()

    /** Returns the staff-facing prescription. */
    fun prescription(id: UUID) = port.prescription(id)

    /** Returns patient-safe status for a private token. */
    fun tracking(token: UUID) = port.tracking(token)

    /** Returns open tasks for a staff role. */
    fun tasks(type: TaskType) = port.tasks(type)

    /** Returns only currently called public ticket numbers. */
    fun calledTickets() = port.calledTickets()
}
