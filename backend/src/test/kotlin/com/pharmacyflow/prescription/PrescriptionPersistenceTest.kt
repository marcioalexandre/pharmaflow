package com.pharmacyflow.prescription

import com.pharmacyflow.PharmacyFlowApplication
import com.pharmacyflow.messaging.adapter.outbound.persistence.OutboxRelay
import com.pharmacyflow.messaging.application.model.HandleWorkflowEvent
import com.pharmacyflow.messaging.application.usecase.WorkflowEventHandler
import com.pharmacyflow.prescription.application.exception.IdempotencyConflictException
import com.pharmacyflow.prescription.application.model.CreatePrescriptionCommand
import com.pharmacyflow.prescription.application.model.WorkflowAction
import com.pharmacyflow.prescription.application.usecase.CreatePrescriptionService
import com.pharmacyflow.prescription.application.usecase.PrescriptionWorkflowService
import com.pharmacyflow.prescription.domain.PrescriptionLine
import com.pharmacyflow.prescription.domain.PrescriptionStatus
import com.pharmacyflow.prescription.domain.exception.InvalidTransitionException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.springframework.amqp.core.Message
import org.springframework.amqp.rabbit.connection.CorrelationData
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.support.TransactionTemplate
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.containers.RabbitMQContainer
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Verifies real database reservation, idempotency and rejection transactions. */
class PrescriptionPersistenceTest :
    FunSpec({
        val postgres = PostgreSQLContainer<Nothing>("postgres:17.6")
        val rabbit = RabbitMQContainer("rabbitmq:4.1.4-management")
        var appContext: ConfigurableApplicationContext? = null
        lateinit var jdbc: JdbcTemplate
        lateinit var creator: CreatePrescriptionService
        lateinit var workflow: PrescriptionWorkflowService
        lateinit var relay: OutboxRelay
        lateinit var amqp: RabbitTemplate
        lateinit var handler: WorkflowEventHandler
        lateinit var transaction: TransactionTemplate
        beforeSpec {
            postgres.start()
            rabbit.start()
            val started =
                SpringApplicationBuilder(PharmacyFlowApplication::class.java)
                    .profiles("test")
                    .properties(
                        "server.port=0",
                        "spring.datasource.url=${postgres.jdbcUrl}",
                        "spring.datasource.username=${postgres.username}",
                        "spring.datasource.password=${postgres.password}",
                        "spring.rabbitmq.host=${rabbit.host}",
                        "spring.rabbitmq.port=${rabbit.amqpPort}",
                        "spring.rabbitmq.username=${rabbit.adminUsername}",
                        "spring.rabbitmq.password=${rabbit.adminPassword}",
                        "spring.rabbitmq.listener.simple.auto-startup=false",
                    ).run()
            appContext = started
            jdbc = started.getBean(JdbcTemplate::class.java)
            creator = started.getBean(CreatePrescriptionService::class.java)
            workflow = started.getBean(PrescriptionWorkflowService::class.java)
            relay = started.getBean(OutboxRelay::class.java)
            amqp = started.getBean(RabbitTemplate::class.java)
            handler = started.getBean(WorkflowEventHandler::class.java)
            transaction = started.getBean(TransactionTemplate::class.java)
        }
        afterSpec {
            appContext?.close()
            rabbit.stop()
            postgres.stop()
        }

        fun medication(stock: Int): Long =
            jdbc.queryForObject(
                "INSERT INTO medications(name, available_stock) VALUES (?, ?) RETURNING id",
                Long::class.java,
                UUID.randomUUID().toString(),
                stock,
            )!!
        test("replays a creation and rejects a conflicting request") {
            val id = medication(10)
            val key = UUID.randomUUID()
            val command = CreatePrescriptionCommand(listOf(PrescriptionLine(id, 3)))
            val result = creator.create(key, command)
            creator.create(key, command) shouldBe result
            shouldThrow<IdempotencyConflictException> { creator.create(key, CreatePrescriptionCommand(listOf(PrescriptionLine(id, 4)))) }
            jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, id) shouldBe 7
            jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?", Int::class.java, result.id) shouldBe 1
        }
        test("insufficient stock reserves none of multiple items") {
            val first = medication(10)
            val second = medication(1)
            val result =
                creator.create(
                    UUID.randomUUID(),
                    CreatePrescriptionCommand(listOf(PrescriptionLine(first, 4), PrescriptionLine(second, 2))),
                )
            result.status shouldBe PrescriptionStatus.OUT_OF_STOCK
            jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, first) shouldBe 10
            jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?", Int::class.java, result.id) shouldBe 0
        }
        test("concurrent duplicate requests reserve only once") {
            val id = medication(10)
            val key = UUID.randomUUID()
            val command = CreatePrescriptionCommand(listOf(PrescriptionLine(id, 7)))
            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val futures =
                    (1..2).map {
                        pool.submit<com.pharmacyflow.prescription.application.model.CreatePrescriptionResult> {
                            start.await()
                            creator.create(key, command)
                        }
                    }
                start.countDown()
                val first = futures[0].get(20, TimeUnit.SECONDS)
                val second = futures[1].get(20, TimeUnit.SECONDS)
                first shouldBe second
                jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, id) shouldBe 3
            } finally {
                pool.shutdownNow()
            }
        }
        test("independent concurrent prescriptions cannot oversell stock") {
            val id = medication(10)
            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val futures =
                    listOf(8, 7).map { quantity ->
                        pool.submit<com.pharmacyflow.prescription.application.model.CreatePrescriptionResult> {
                            start.await()
                            creator.create(UUID.randomUUID(), CreatePrescriptionCommand(listOf(PrescriptionLine(id, quantity))))
                        }
                    }
                start.countDown()
                val statuses = futures.map { it.get(20, TimeUnit.SECONDS).status }
                statuses.count { it == PrescriptionStatus.PENDING_APPROVAL } shouldBe 1
                statuses.count { it == PrescriptionStatus.OUT_OF_STOCK } shouldBe 1
                val remaining = jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, id)!!
                (remaining == 2 || remaining == 3) shouldBe true
            } finally {
                pool.shutdownNow()
            }
        }
        test("multi-item competing requests lock in deterministic order") {
            val first = medication(10)
            val second = medication(10)
            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val commands =
                    listOf(
                        CreatePrescriptionCommand(listOf(PrescriptionLine(first, 7), PrescriptionLine(second, 7))),
                        CreatePrescriptionCommand(listOf(PrescriptionLine(second, 8), PrescriptionLine(first, 8))),
                    )
                val futures =
                    commands.map { command ->
                        pool.submit<com.pharmacyflow.prescription.application.model.CreatePrescriptionResult> {
                            start.await()
                            creator.create(UUID.randomUUID(), command)
                        }
                    }
                start.countDown()
                val statuses = futures.map { it.get(20, TimeUnit.SECONDS).status }
                statuses.count { it == PrescriptionStatus.PENDING_APPROVAL } shouldBe 1
                statuses.count { it == PrescriptionStatus.OUT_OF_STOCK } shouldBe 1
                val stock =
                    listOf(
                        first,
                        second,
                    ).map { jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, it)!! }
                stock[0] shouldBe stock[1]
                (stock[0] == 2 || stock[0] == 3) shouldBe true
            } finally {
                pool.shutdownNow()
            }
        }
        test("concurrent conflicting requests with one key have one winner") {
            val id = medication(10)
            val key = UUID.randomUUID()
            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val futures =
                    listOf(2, 3).map { quantity ->
                        pool.submit<String> {
                            start.await()
                            try {
                                creator.create(key, CreatePrescriptionCommand(listOf(PrescriptionLine(id, quantity))))
                                "created"
                            } catch (
                                _: IdempotencyConflictException,
                            ) {
                                "conflict"
                            }
                        }
                    }
                start.countDown()
                futures.map { it.get(20, TimeUnit.SECONDS) }.sorted() shouldBe listOf("conflict", "created")
                val stock = jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, id)!!
                (stock == 7 || stock == 8) shouldBe true
                jdbc.queryForObject("SELECT count(*) FROM idempotency_keys WHERE idempotency_key = ?", Int::class.java, key) shouldBe 1
            } finally {
                pool.shutdownNow()
            }
        }
        test("unknown medication rolls back the idempotency claim so the key can be retried") {
            val id = medication(10)
            val key = UUID.randomUUID()
            shouldThrow<com.pharmacyflow.prescription.domain.exception.InvalidPrescriptionException> {
                creator.create(key, CreatePrescriptionCommand(listOf(PrescriptionLine(id, 1), PrescriptionLine(Long.MAX_VALUE, 1))))
            }
            jdbc.queryForObject("SELECT count(*) FROM idempotency_keys WHERE idempotency_key = ?", Int::class.java, key) shouldBe 0
            jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, id) shouldBe 10
            creator.create(key, CreatePrescriptionCommand(listOf(PrescriptionLine(id, 1)))).status shouldBe
                PrescriptionStatus.PENDING_APPROVAL
        }
        test("failure after business and outbox writes rolls back stock and key") {
            val id = medication(10)
            val key = UUID.randomUUID()
            val command = CreatePrescriptionCommand(listOf(PrescriptionLine(id, 3)))
            var prescriptionId: UUID? = null
            shouldThrow<IllegalStateException> {
                transaction.executeWithoutResult {
                    prescriptionId = creator.create(key, command).id
                    throw IllegalStateException("Simulated failure before commit")
                }
            }
            jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, id) shouldBe 10
            jdbc.queryForObject("SELECT count(*) FROM prescriptions WHERE id = ?", Int::class.java, prescriptionId) shouldBe 0
            jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?", Int::class.java, prescriptionId) shouldBe 0
            jdbc.queryForObject("SELECT count(*) FROM idempotency_keys WHERE idempotency_key = ?", Int::class.java, key) shouldBe 0
            creator.create(key, command).status shouldBe PrescriptionStatus.PENDING_APPROVAL
        }
        test("rejection restores stock once and repeated rejection conflicts") {
            val id = medication(10)
            val created = creator.create(UUID.randomUUID(), CreatePrescriptionCommand(listOf(PrescriptionLine(id, 3))))
            jdbc.update(
                "INSERT INTO workflow_tasks(id, prescription_id, type, status) VALUES (?, ?, 'APPROVAL', 'OPEN')",
                UUID.randomUUID(),
                created.id,
            )
            workflow.apply(created.id, WorkflowAction.REJECT).status shouldBe PrescriptionStatus.REJECTED
            shouldThrow<InvalidTransitionException> { workflow.apply(created.id, WorkflowAction.REJECT) }
            jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, id) shouldBe 10
        }
        test("relay routes a confirmed event and inbox deduplicates task creation") {
            jdbc.update("UPDATE outbox_events SET published_at = CURRENT_TIMESTAMP WHERE published_at IS NULL")
            val medicationId = medication(10)
            val result = creator.create(UUID.randomUUID(), CreatePrescriptionCommand(listOf(PrescriptionLine(medicationId, 2))))
            val eventId = jdbc.queryForObject("SELECT event_id FROM outbox_events WHERE aggregate_id = ?", UUID::class.java, result.id)!!
            relay.relay()
            val delivered = amqp.receive("pharmacy.approval.queue", 5000) ?: error("Event was not routed")
            delivered.messageProperties.messageId shouldBe eventId.toString()
            jdbc.queryForObject(
                "SELECT published_at IS NOT NULL FROM outbox_events WHERE event_id = ?",
                Boolean::class.java,
                eventId,
            ) shouldBe
                true
            val command = HandleWorkflowEvent("approval", eventId, result.id, "prescription.stock.reserved", "PENDING_APPROVAL", "APPROVAL")
            handler.handle(command)
            handler.handle(command)
            jdbc.queryForObject(
                "SELECT count(*) FROM workflow_tasks WHERE prescription_id = ? AND type = 'APPROVAL'",
                Int::class.java,
                result.id,
            ) shouldBe
                1
        }
        test("unroutable publication remains pending with a recorded attempt") {
            jdbc.update("UPDATE outbox_events SET published_at = CURRENT_TIMESTAMP WHERE published_at IS NULL")
            val eventId = UUID.randomUUID()
            jdbc.update(
                "INSERT INTO outbox_events(event_id, aggregate_id, event_type, payload) VALUES (?, ?, 'unroutable.test', CAST('{}' AS jsonb))",
                eventId,
                UUID.randomUUID(),
            )
            relay.relay()
            jdbc.queryForObject("SELECT published_at IS NULL FROM outbox_events WHERE event_id = ?", Boolean::class.java, eventId) shouldBe
                true
            jdbc.queryForObject("SELECT attempts FROM outbox_events WHERE event_id = ?", Int::class.java, eventId) shouldBe 1
        }
        test("simulated negative confirm and timeout leave events pending") {
            for (negative in listOf(true, false)) {
                jdbc.update("UPDATE outbox_events SET published_at = CURRENT_TIMESTAMP WHERE published_at IS NULL")
                val eventId = UUID.randomUUID()
                jdbc.update(
                    "INSERT INTO outbox_events(event_id, aggregate_id, event_type, payload) VALUES (?, ?, 'simulated.test', CAST('{}' AS jsonb))",
                    eventId,
                    UUID.randomUUID(),
                )
                val simulated =
                    object : RabbitTemplate(amqp.connectionFactory!!) {
                        override fun send(
                            exchange: String?,
                            routingKey: String?,
                            message: Message,
                            correlationData: CorrelationData?,
                        ) {
                            if (negative) correlationData!!.future.complete(CorrelationData.Confirm(false, "simulated nack"))
                        }
                    }
                OutboxRelay(jdbc, simulated, transaction).relay()
                jdbc.queryForObject(
                    "SELECT published_at IS NULL FROM outbox_events WHERE event_id = ?",
                    Boolean::class.java,
                    eventId,
                ) shouldBe
                    true
                jdbc.queryForObject("SELECT attempts FROM outbox_events WHERE event_id = ?", Int::class.java, eventId) shouldBe 1
            }
        }
        test("consumer failure rolls back the inbox claim") {
            val eventId = UUID.randomUUID()
            val command =
                HandleWorkflowEvent("approval", eventId, UUID.randomUUID(), "prescription.stock.reserved", "PENDING_APPROVAL", "APPROVAL")
            shouldThrow<org.springframework.dao.InvalidDataAccessApiUsageException> { handler.handle(command) }
            jdbc.queryForObject("SELECT count(*) FROM processed_messages WHERE event_id = ?", Int::class.java, eventId) shouldBe 0
        }
        test("consumer task and inbox claim roll back together after mutation") {
            val medicationId = medication(10)
            val created = creator.create(UUID.randomUUID(), CreatePrescriptionCommand(listOf(PrescriptionLine(medicationId, 1))))
            val eventId = UUID.randomUUID()
            val command =
                HandleWorkflowEvent("approval", eventId, created.id, "prescription.stock.reserved", "PENDING_APPROVAL", "APPROVAL")
            shouldThrow<IllegalStateException> {
                transaction.executeWithoutResult {
                    handler.handle(command)
                    throw IllegalStateException("Simulated consumer rollback")
                }
            }
            jdbc.queryForObject("SELECT count(*) FROM processed_messages WHERE event_id = ?", Int::class.java, eventId) shouldBe 0
            jdbc.queryForObject("SELECT count(*) FROM workflow_tasks WHERE prescription_id = ?", Int::class.java, created.id) shouldBe 0
            handler.handle(command)
            jdbc.queryForObject("SELECT count(*) FROM workflow_tasks WHERE prescription_id = ?", Int::class.java, created.id) shouldBe 1
        }
        test("stale workflow delivery does not regress state or create a task") {
            val medicationId = medication(10)
            val created = creator.create(UUID.randomUUID(), CreatePrescriptionCommand(listOf(PrescriptionLine(medicationId, 1))))
            jdbc.update("UPDATE prescriptions SET status = 'APPROVED' WHERE id = ?", created.id)
            val eventId = UUID.randomUUID()
            handler.handle(
                HandleWorkflowEvent("approval", eventId, created.id, "prescription.stock.reserved", "PENDING_APPROVAL", "APPROVAL"),
            )
            jdbc.queryForObject("SELECT status FROM prescriptions WHERE id = ?", String::class.java, created.id) shouldBe "APPROVED"
            jdbc.queryForObject("SELECT count(*) FROM workflow_tasks WHERE prescription_id = ?", Int::class.java, created.id) shouldBe 0
            jdbc.queryForObject("SELECT count(*) FROM processed_messages WHERE event_id = ?", Int::class.java, eventId) shouldBe 1
        }
        test("database rejects negative stock even outside the use case") {
            val id = medication(2)
            shouldThrow<org.springframework.dao.DataIntegrityViolationException> {
                jdbc.update("UPDATE medications SET available_stock = -1 WHERE id = ?", id)
            }
            jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, id) shouldBe 2
        }
        test("concurrent duplicate inbox deliveries create one task") {
            val medicationId = medication(10)
            val result = creator.create(UUID.randomUUID(), CreatePrescriptionCommand(listOf(PrescriptionLine(medicationId, 1))))
            val eventId = UUID.randomUUID()
            val command = HandleWorkflowEvent("approval", eventId, result.id, "prescription.stock.reserved", "PENDING_APPROVAL", "APPROVAL")
            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val futures =
                    (1..2).map {
                        pool.submit {
                            start.await()
                            handler.handle(command)
                        }
                    }
                start.countDown()
                futures.forEach { it.get(20, TimeUnit.SECONDS) }
                jdbc.queryForObject("SELECT count(*) FROM workflow_tasks WHERE prescription_id = ?", Int::class.java, result.id) shouldBe 1
                jdbc.queryForObject("SELECT count(*) FROM processed_messages WHERE event_id = ?", Int::class.java, eventId) shouldBe 1
            } finally {
                pool.shutdownNow()
            }
        }
        test("rollback after confirmed publication causes safe duplicate delivery") {
            jdbc.update("UPDATE outbox_events SET published_at = CURRENT_TIMESTAMP WHERE published_at IS NULL")
            while (amqp.receive("pharmacy.approval.queue") != null) { }
            val medicationId = medication(10)
            val result = creator.create(UUID.randomUUID(), CreatePrescriptionCommand(listOf(PrescriptionLine(medicationId, 1))))
            val eventId = jdbc.queryForObject("SELECT event_id FROM outbox_events WHERE aggregate_id = ?", UUID::class.java, result.id)!!
            shouldThrow<IllegalStateException> {
                transaction.executeWithoutResult {
                    relay.relay()
                    throw IllegalStateException("Simulated post-confirmation crash")
                }
            }
            jdbc.queryForObject("SELECT published_at IS NULL FROM outbox_events WHERE event_id = ?", Boolean::class.java, eventId) shouldBe
                true
            relay.relay()
            val first = amqp.receive("pharmacy.approval.queue", 5000) ?: error("First delivery missing")
            val second = amqp.receive("pharmacy.approval.queue", 5000) ?: error("Second delivery missing")
            first.messageProperties.messageId shouldBe eventId.toString()
            second.messageProperties.messageId shouldBe eventId.toString()
            val command = HandleWorkflowEvent("approval", eventId, result.id, "prescription.stock.reserved", "PENDING_APPROVAL", "APPROVAL")
            handler.handle(command)
            handler.handle(command)
            jdbc.queryForObject("SELECT count(*) FROM workflow_tasks WHERE prescription_id = ?", Int::class.java, result.id) shouldBe 1
        }
        test("broker outage leaves committed event pending and recovery publishes it") {
            jdbc.update("UPDATE outbox_events SET published_at = CURRENT_TIMESTAMP WHERE published_at IS NULL")
            val medicationId = medication(10)
            val created = creator.create(UUID.randomUUID(), CreatePrescriptionCommand(listOf(PrescriptionLine(medicationId, 1))))
            val eventId = jdbc.queryForObject("SELECT event_id FROM outbox_events WHERE aggregate_id = ?", UUID::class.java, created.id)!!
            rabbit.execInContainer("rabbitmqctl", "stop_app").exitCode shouldBe 0
            try {
                relay.relay()
                jdbc.queryForObject(
                    "SELECT published_at IS NULL FROM outbox_events WHERE event_id = ?",
                    Boolean::class.java,
                    eventId,
                ) shouldBe
                    true
                jdbc.queryForObject("SELECT attempts FROM outbox_events WHERE event_id = ?", Int::class.java, eventId) shouldBe 1
            } finally {
                rabbit.execInContainer("rabbitmqctl", "start_app").exitCode shouldBe 0
            }
            jdbc.update("UPDATE outbox_events SET next_attempt_at = CURRENT_TIMESTAMP WHERE event_id = ?", eventId)
            relay.relay()
            jdbc.queryForObject(
                "SELECT published_at IS NOT NULL FROM outbox_events WHERE event_id = ?",
                Boolean::class.java,
                eventId,
            ) shouldBe
                true
        }
        test("idempotent result survives application restart") {
            jdbc.update("UPDATE outbox_events SET published_at = CURRENT_TIMESTAMP WHERE published_at IS NULL")
            val id = medication(10)
            val key = UUID.randomUUID()
            val command = CreatePrescriptionCommand(listOf(PrescriptionLine(id, 3)))
            val original = creator.create(key, command)
            appContext!!.close()
            val restarted =
                SpringApplicationBuilder(PharmacyFlowApplication::class.java)
                    .profiles("test")
                    .properties(
                        "server.port=0",
                        "spring.datasource.url=${postgres.jdbcUrl}",
                        "spring.datasource.username=${postgres.username}",
                        "spring.datasource.password=${postgres.password}",
                        "spring.rabbitmq.host=${rabbit.host}",
                        "spring.rabbitmq.port=${rabbit.amqpPort}",
                        "spring.rabbitmq.username=${rabbit.adminUsername}",
                        "spring.rabbitmq.password=${rabbit.adminPassword}",
                        "spring.rabbitmq.listener.simple.auto-startup=false",
                    ).run()
            appContext = restarted
            creator = restarted.getBean(CreatePrescriptionService::class.java)
            jdbc = restarted.getBean(JdbcTemplate::class.java)
            creator.create(key, command) shouldBe original
            jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, id) shouldBe 7
            jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?", Int::class.java, original.id) shouldBe 1
            restarted.getBean(OutboxRelay::class.java).relay()
            jdbc.queryForObject(
                "SELECT published_at IS NOT NULL FROM outbox_events WHERE aggregate_id = ?",
                Boolean::class.java,
                original.id,
            ) shouldBe
                true
        }
    })
