package com.pharmacyflow.infrastructure.messaging

import com.pharmacyflow.messaging.application.port.outbound.WorkflowInboxPort
import com.pharmacyflow.messaging.application.usecase.WorkflowEventHandler
import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.Declarables
import org.springframework.amqp.core.DirectExchange
import org.springframework.amqp.core.QueueBuilder
import org.springframework.amqp.core.TopicExchange
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling

/** Configures the durable workflow exchange, queues and dead-letter destinations. */
@Configuration
@EnableScheduling
class MessagingConfiguration {
    /** Wires the framework-independent message handler to the transactional inbox. */
    @Bean
    fun workflowEventHandler(port: WorkflowInboxPort) = WorkflowEventHandler(port)

    /** Declares one durable work queue and dead-letter queue for each workflow stage. */
    @Bean
    fun pharmacyTopology(): Declarables {
        val exchange = TopicExchange("pharmacy.events", true, false)
        val dead = DirectExchange("pharmacy.dead", true, false)
        val objects = mutableListOf<org.springframework.amqp.core.Declarable>(exchange, dead)
        listOf(
            "approval" to "prescription.stock.reserved",
            "packaging" to "prescription.approved",
            "delivery" to "prescription.packaged",
        ).forEach { (name, routing) ->
            val queue =
                QueueBuilder
                    .durable("pharmacy.$name.queue")
                    .deadLetterExchange("pharmacy.dead")
                    .deadLetterRoutingKey(name)
                    .build()
            val dlq = QueueBuilder.durable("pharmacy.$name.dlq").build()
            objects.add(queue)
            objects.add(dlq)
            objects.add(BindingBuilder.bind(queue).to(exchange).`with`(routing))
            objects.add(BindingBuilder.bind(dlq).to(dead).`with`(name))
        }
        return Declarables(objects)
    }
}
