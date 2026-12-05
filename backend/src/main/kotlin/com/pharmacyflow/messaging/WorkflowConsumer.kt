package com.pharmacyflow.messaging

import com.pharmacyflow.messaging.application.model.HandleWorkflowEvent
import com.pharmacyflow.messaging.application.usecase.WorkflowEventHandler
import org.springframework.amqp.AmqpRejectAndDontRequeueException
import org.springframework.amqp.core.Message
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

/** Receives broker messages and delegates database work through an application use case. */
@Component
class WorkflowConsumer(
    private val handler: WorkflowEventHandler,
    private val json: ObjectMapper,
) {
    /** Routes stock reservations to an approval task. */
    @RabbitListener(queues = ["pharmacy.approval.queue"])
    fun approval(message: Message) = consume(message, "approval", "prescription.stock.reserved", "PENDING_APPROVAL", "APPROVAL")

    /** Routes approvals to a packaging task. */
    @RabbitListener(queues = ["pharmacy.packaging.queue"])
    fun packaging(message: Message) = consume(message, "packaging", "prescription.approved", "APPROVED", "PACKAGING")

    /** Routes completed packaging to a delivery task. */
    @RabbitListener(queues = ["pharmacy.delivery.queue"])
    fun delivery(message: Message) = consume(message, "delivery", "prescription.packaged", "READY_FOR_PICKUP", "DELIVERY")

    private fun consume(
        message: Message,
        consumer: String,
        expectedType: String,
        state: String,
        task: String,
    ) {
        val event =
            try {
                json.readValue(message.body, WorkflowEvent::class.java)
            } catch (
                _: Exception,
            ) {
                throw AmqpRejectAndDontRequeueException("Invalid workflow event")
            }
        if (event.schemaVersion != 1 || event.eventType != expectedType ||
            message.messageProperties.messageId != event.eventId.toString()
        ) {
            throw AmqpRejectAndDontRequeueException("Unsupported workflow event")
        }
        handler.handle(HandleWorkflowEvent(consumer, event.eventId, event.prescriptionId, event.eventType, state, task))
    }
}
