package com.pharmacyflow.messaging.adapter.outbound.persistence

import com.pharmacyflow.messaging.PendingEvent
import org.slf4j.LoggerFactory
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageDeliveryMode
import org.springframework.amqp.core.MessageProperties
import org.springframework.amqp.rabbit.connection.CorrelationData
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Publishes a bounded number of pending events using correlated confirms and mandatory returns. */
@Component
class OutboxRelay(
    private val jdbc: JdbcTemplate,
    private val rabbit: RabbitTemplate,
    private val transaction: TransactionTemplate,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** Attempts one event per invocation, preserving pending failures for retry. */
    fun relay() {
        transaction.executeWithoutResult {
            val event =
                jdbc
                    .query(
                        "SELECT event_id, event_type, payload::text, attempts FROM outbox_events WHERE published_at IS NULL AND next_attempt_at <= CURRENT_TIMESTAMP ORDER BY created_at, event_id LIMIT 1 FOR UPDATE SKIP LOCKED",
                    ) { rs, _ ->
                        PendingEvent(rs.getObject(1, UUID::class.java), rs.getString(2), rs.getString(3), rs.getInt(4))
                    }.singleOrNull() ?: return@executeWithoutResult
            try {
                val properties =
                    MessageProperties().apply {
                        contentType = MessageProperties.CONTENT_TYPE_JSON
                        deliveryMode = MessageDeliveryMode.PERSISTENT
                        setMessageId(event.eventId.toString())
                    }
                val correlation = CorrelationData(event.eventId.toString())
                rabbit.send("pharmacy.events", event.eventType, Message(event.payload.toByteArray(Charsets.UTF_8), properties), correlation)
                val confirmation = correlation.future.get(5, TimeUnit.SECONDS)
                check(confirmation.isAck && correlation.returned == null) { "Publication not confirmed or not routed" }
                jdbc.update(
                    "UPDATE outbox_events SET published_at = CURRENT_TIMESTAMP, last_error = NULL WHERE event_id = ?",
                    event.eventId,
                )
                log.info("Outbox event {} type {} confirmed and routed", event.eventId, event.eventType)
            } catch (error: Exception) {
                val attempts = event.attempts + 1
                val delay = (1L shl minOf(attempts, 8)).coerceAtMost(300)
                jdbc.update(
                    "UPDATE outbox_events SET attempts = ?, next_attempt_at = ?, last_error = ? WHERE event_id = ?",
                    attempts,
                    Timestamp.from(Instant.now().plusSeconds(delay)),
                    "Publication failed",
                    event.eventId,
                )
                log.warn("Outbox event {} type {} attempt {} failed; retry scheduled", event.eventId, event.eventType, attempts)
            }
        }
    }
}

/** Schedules the relay separately so tests can disable scheduling and invoke it directly. */
@Component
@ConditionalOnProperty(prefix = "pharmacy.relay", name = ["enabled"], havingValue = "true", matchIfMissing = true)
class OutboxRelayScheduler(
    private val relay: OutboxRelay,
) {
    /** Performs one scheduled relay attempt. */
    @Scheduled(fixedDelayString = "\${pharmacy.relay.delay-ms:1000}")
    fun tick() = relay.relay()
}
