package com.pharmacyflow.messaging.adapter.outbound.persistence

import com.pharmacyflow.messaging.application.model.HandleWorkflowEvent
import com.pharmacyflow.messaging.application.port.outbound.WorkflowInboxPort
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** Implements the inbox claim and durable task creation in one database transaction. */
@Repository
class WorkflowInboxAdapter(
    private val jdbc: JdbcTemplate,
) : WorkflowInboxPort {
    private val log = LoggerFactory.getLogger(javaClass)

    /** Claims an event once and creates its task only in the expected prescription state. */
    @Transactional
    override fun consume(command: HandleWorkflowEvent) {
        val claim =
            jdbc.update(
                "INSERT INTO processed_messages(consumer_name, event_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                command.consumer,
                command.eventId,
            )
        if (claim == 0) return
        val states =
            jdbc.query(
                "SELECT status FROM prescriptions WHERE id = ? FOR UPDATE",
                { rs, _ -> rs.getString(1) },
                command.prescriptionId,
            )
        val state = states.singleOrNull() ?: throw IllegalStateException("Prescription does not exist")
        if (state == command.expectedState) {
            jdbc.update(
                "INSERT INTO workflow_tasks(id, prescription_id, type, status) VALUES (?, ?, ?, 'OPEN') ON CONFLICT (prescription_id, type) DO NOTHING",
                UUID.randomUUID(),
                command.prescriptionId,
                command.taskType,
            )
        } else {
            log.warn(
                "Stale workflow event {} type {} for aggregate {} ignored in state {}",
                command.eventId,
                command.eventType,
                command.prescriptionId,
                state,
            )
        }
    }
}
