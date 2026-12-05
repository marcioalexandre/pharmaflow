package com.pharmacyflow.prescription

import com.pharmacyflow.PharmacyFlowApplication
import com.pharmacyflow.messaging.WorkflowEvent
import com.pharmacyflow.messaging.adapter.outbound.persistence.OutboxRelay
import com.pharmacyflow.prescription.application.model.WorkflowAction
import com.pharmacyflow.prescription.application.usecase.PrescriptionWorkflowService
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageProperties
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.web.server.context.WebServerApplicationContext
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.support.TransactionTemplate
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.containers.RabbitMQContainer
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds

/** Exercises the complete HTTP workflow with real database, broker and durable tasks. */
class WorkflowIntegrationTest :
    FunSpec({
        val postgres = PostgreSQLContainer<Nothing>("postgres:17.6")
        val rabbit = RabbitMQContainer("rabbitmq:4.1.4-management")
        var context: ConfigurableApplicationContext? = null
        lateinit var jdbc: JdbcTemplate
        lateinit var mapper: ObjectMapper
        lateinit var relay: OutboxRelay
        lateinit var amqp: RabbitTemplate
        lateinit var transaction: TransactionTemplate
        lateinit var workflow: PrescriptionWorkflowService
        var port = 0
        val client = HttpClient.newHttpClient()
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
                    ).run()
            context = started
            port = (started as WebServerApplicationContext).webServer!!.port
            jdbc = started.getBean(JdbcTemplate::class.java)
            mapper = started.getBean(ObjectMapper::class.java)
            relay = started.getBean(OutboxRelay::class.java)
            amqp = started.getBean(RabbitTemplate::class.java)
            transaction = started.getBean(TransactionTemplate::class.java)
            workflow = started.getBean(PrescriptionWorkflowService::class.java)
        }
        afterSpec {
            context?.close()
            rabbit.stop()
            postgres.stop()
        }

        fun get(path: String): HttpResponse<String> =
            client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:$port$path")).GET().build(),
                HttpResponse.BodyHandlers.ofString(),
            )

        fun post(
            path: String,
            body: String = "",
            key: String? = null,
        ): HttpResponse<String> {
            val builder = HttpRequest.newBuilder(URI.create("http://localhost:$port$path")).header("Content-Type", "application/json")
            if (key != null) builder.header("Idempotency-Key", key)
            return client.send(builder.POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString())
        }
        test("prescription travels through real broker tasks to collection") {
            val medicationId =
                jdbc.queryForObject(
                    "INSERT INTO medications(name, available_stock) VALUES ('Integration item', 10) RETURNING id",
                    Long::class.java,
                )!!
            get("/api/medications").statusCode() shouldBe 200
            get("/api/staff/tasks?type=INVALID").statusCode() shouldBe 400
            get("/api/prescriptions/${UUID.randomUUID()}").statusCode() shouldBe 404
            get("/api/prescriptions/not-a-uuid").statusCode() shouldBe 400
            val key = UUID.randomUUID().toString()
            val body = """{"items":[{"medicationId":$medicationId,"quantity":2}]}"""
            post("/api/prescriptions", body).statusCode() shouldBe 400
            post("/api/prescriptions", body, "not-a-uuid").statusCode() shouldBe 400
            post("/api/prescriptions", "{", UUID.randomUUID().toString()).statusCode() shouldBe 400
            post("/api/prescriptions", """{"items":[]}""", UUID.randomUUID().toString()).statusCode() shouldBe 400
            post(
                "/api/prescriptions",
                """{"items":[{"medicationId":$medicationId,"quantity":0}]}""",
                UUID.randomUUID().toString(),
            ).statusCode() shouldBe
                400
            post(
                "/api/prescriptions",
                """{"items":[{"medicationId":$medicationId,"quantity":1},{"medicationId":$medicationId,"quantity":1}]}""",
                UUID.randomUUID().toString(),
            ).statusCode() shouldBe
                400
            val created = post("/api/prescriptions", body, key)
            created.statusCode() shouldBe 201
            val replay = post("/api/prescriptions", body, key)
            replay.statusCode() shouldBe 201
            mapper.readTree(replay.body()) shouldBe mapper.readTree(created.body())
            val response = mapper.readTree(created.body())
            val id = response.get("id").asString()
            val token = response.get("trackingToken").asString()
            val ticketNumber = response.get("ticketNumber").asLong()
            get("/api/prescriptions/$id").statusCode() shouldBe 200
            post("/api/prescriptions", """{"items":[{"medicationId":$medicationId,"quantity":3}]}""", key).statusCode() shouldBe 409
            post("/api/prescriptions/$id/deliver").statusCode() shouldBe 409
            post("/api/prescriptions/$id/start-packaging").statusCode() shouldBe 409
            get("/api/tracking/${UUID.randomUUID()}").statusCode() shouldBe 404
            get("/api/tracking/${UUID.randomUUID()}/events").statusCode() shouldBe 404
            val initialTracking = mapper.readTree(get("/api/tracking/$token").body())
            initialTracking.has("id") shouldBe false
            initialTracking.has("items") shouldBe false
            relay.relay()
            eventually(10.seconds) { mapper.readTree(get("/api/staff/tasks?type=APPROVAL").body()).size() shouldBe 1 }
            post("/api/prescriptions/$id/approve").statusCode() shouldBe 200
            post("/api/prescriptions/$id/approve").statusCode() shouldBe 409
            post("/api/prescriptions/$id/complete-packaging").statusCode() shouldBe 409
            relay.relay()
            eventually(10.seconds) { mapper.readTree(get("/api/staff/tasks?type=PACKAGING").body()).size() shouldBe 1 }
            post("/api/prescriptions/$id/start-packaging").statusCode() shouldBe 200
            post("/api/prescriptions/$id/start-packaging").statusCode() shouldBe 409
            post("/api/prescriptions/$id/complete-packaging").statusCode() shouldBe 200
            post("/api/prescriptions/$id/complete-packaging").statusCode() shouldBe 409
            relay.relay()
            eventually(10.seconds) { mapper.readTree(get("/api/staff/tasks?type=DELIVERY").body()).size() shouldBe 1 }
            post("/api/prescriptions/$id/call").statusCode() shouldBe 200
            post("/api/prescriptions/$id/call").statusCode() shouldBe 409
            mapper.readTree(get("/api/tracking/$token").body()).get("status").asString() shouldBe "CALLED"
            val calledTickets = mapper.readTree(get("/api/waiting-room").body()).get("tickets")
            calledTickets.any { it.asLong() == ticketNumber } shouldBe true
            val otherId = UUID.randomUUID()
            val otherToken = UUID.randomUUID()
            jdbc.update("INSERT INTO prescriptions(id, tracking_token, status) VALUES (?, ?, 'PENDING_APPROVAL')", otherId, otherToken)
            val streamRequest =
                HttpRequest
                    .newBuilder(
                        URI.create("http://localhost:$port/api/tracking/$token/events"),
                    ).header("Accept", "text/event-stream")
                    .GET()
                    .build()
            val stream = client.sendAsync(streamRequest, HttpResponse.BodyHandlers.ofInputStream()).get(10, TimeUnit.SECONDS)
            val reader = stream.body().bufferedReader()
            val executor = Executors.newSingleThreadExecutor()

            fun nextStatus(): String {
                while (true) {
                    val line = reader.readLine() ?: error("Tracking stream closed")
                    if (line.startsWith("data:")) return mapper.readTree(line.removePrefix("data:")).get("status").asString()
                }
            }
            try {
                executor.submit<String> { nextStatus() }.get(10, TimeUnit.SECONDS) shouldBe "CALLED"
                val entered = CountDownLatch(1)
                val release = CountDownLatch(1)
                val transactionWorker = Executors.newSingleThreadExecutor()
                val rollback =
                    transactionWorker.submit {
                        try {
                            transaction.executeWithoutResult {
                                workflow.apply(UUID.fromString(id), WorkflowAction.DELIVER)
                                entered.countDown()
                                check(release.await(15, TimeUnit.SECONDS))
                                throw IllegalStateException("Simulated rollback")
                            }
                        } catch (_: IllegalStateException) {
                        }
                    }
                try {
                    entered.await(10, TimeUnit.SECONDS) shouldBe true
                    jdbc.update("UPDATE prescriptions SET status = 'APPROVED', version = version + 1 WHERE id = ?", otherId)
                    mapper.readTree(get("/api/tracking/$otherToken").body()).get("status").asString() shouldBe "APPROVED"
                    val nextLine =
                        executor
                            .submit<String> {
                                var line: String
                                do {
                                    line = reader.readLine() ?: error("Tracking stream closed")
                                } while (line.isEmpty())
                                line
                            }.get(10, TimeUnit.SECONDS)
                    nextLine.startsWith(":") shouldBe true
                } finally {
                    release.countDown()
                    rollback.get(10, TimeUnit.SECONDS)
                    transactionWorker.shutdownNow()
                }
                post("/api/prescriptions/$id/deliver").statusCode() shouldBe 200
                executor.submit<String> { nextStatus() }.get(12, TimeUnit.SECONDS) shouldBe "DELIVERED"
            } finally {
                stream.body().close()
                executor.shutdownNow()
            }
            val reconnected = client.sendAsync(streamRequest, HttpResponse.BodyHandlers.ofInputStream()).get(10, TimeUnit.SECONDS)
            try {
                val reconnectedReader = reconnected.body().bufferedReader()
                val pool = Executors.newSingleThreadExecutor()
                try {
                    val resumed =
                        pool
                            .submit<String> {
                                while (true) {
                                    val line = reconnectedReader.readLine() ?: error("Tracking stream closed")
                                    if (line.startsWith(
                                            "data:",
                                        )
                                    ) {
                                        return@submit mapper.readTree(line.removePrefix("data:")).get("status").asString()
                                    }
                                }
                                @Suppress("UNREACHABLE_CODE")
                                ""
                            }.get(10, TimeUnit.SECONDS)
                    resumed shouldBe "DELIVERED"
                } finally {
                    pool.shutdownNow()
                }
            } finally {
                reconnected.body().close()
            }
            mapper.readTree(get("/api/tracking/$token").body()).get("status").asString() shouldBe "DELIVERED"
            post("/api/prescriptions/$id/deliver").statusCode() shouldBe 409
            mapper.readTree(get("/api/waiting-room").body()).get("tickets").any { it.asLong() == ticketNumber } shouldBe false
            jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, medicationId) shouldBe 8
        }
        test("pharmacist call exposes the matching patient ticket until delivery") {
            val prescriptionId = UUID.randomUUID()
            val trackingToken = UUID.randomUUID()
            val ticketNumber =
                jdbc.queryForObject(
                    "INSERT INTO prescriptions(id, tracking_token, status) VALUES (?, ?, 'READY_FOR_PICKUP') RETURNING ticket_number",
                    Long::class.java,
                    prescriptionId,
                    trackingToken,
                )!!
            jdbc.update(
                "INSERT INTO workflow_tasks(id, prescription_id, type, status) VALUES (?, ?, 'DELIVERY', 'OPEN')",
                UUID.randomUUID(),
                prescriptionId,
            )

            val beforeCall = mapper.readTree(get("/api/tracking/$trackingToken").body())
            beforeCall.get("ticketNumber").asLong() shouldBe ticketNumber
            beforeCall.get("status").asString() shouldBe "READY_FOR_PICKUP"
            mapper.readTree(get("/api/waiting-room").body()).get("tickets").any { it.asLong() == ticketNumber } shouldBe false

            post("/api/prescriptions/$prescriptionId/call").statusCode() shouldBe 200

            val calledTickets = mapper.readTree(get("/api/waiting-room").body()).get("tickets")
            calledTickets.any { it.asLong() == ticketNumber } shouldBe true
            val patientView = mapper.readTree(get("/api/tracking/$trackingToken").body())
            patientView.get("ticketNumber").asLong() shouldBe ticketNumber
            patientView.get("status").asString() shouldBe "CALLED"
            patientView.has("id") shouldBe false
            patientView.has("items") shouldBe false

            post("/api/prescriptions/$prescriptionId/deliver").statusCode() shouldBe 200
            mapper.readTree(get("/api/waiting-room").body()).get("tickets").any { it.asLong() == ticketNumber } shouldBe false
            mapper.readTree(get("/api/tracking/$trackingToken").body()).get("status").asString() shouldBe "DELIVERED"
        }
        test("failed consumer rolls back its claim and dead-letter replay succeeds") {
            val eventId = UUID.randomUUID()
            val prescriptionId = UUID.randomUUID()
            val event = WorkflowEvent(eventId, prescriptionId, "prescription.stock.reserved", Instant.now(), 1)
            val properties =
                MessageProperties().apply {
                    setMessageId(eventId.toString())
                    contentType = MessageProperties.CONTENT_TYPE_JSON
                }
            amqp.send("pharmacy.events", "prescription.stock.reserved", Message(mapper.writeValueAsBytes(event), properties))
            val dead = amqp.receive("pharmacy.approval.dlq", 15000) ?: error("Failed delivery did not reach the dead-letter queue")
            dead.messageProperties.messageId shouldBe eventId.toString()
            jdbc.queryForObject("SELECT count(*) FROM processed_messages WHERE event_id = ?", Int::class.java, eventId) shouldBe 0
            jdbc.update(
                "INSERT INTO prescriptions(id, tracking_token, status) VALUES (?, ?, 'PENDING_APPROVAL')",
                prescriptionId,
                UUID.randomUUID(),
            )
            amqp.send("pharmacy.events", "prescription.stock.reserved", dead)
            eventually(10.seconds) {
                jdbc.queryForObject(
                    "SELECT count(*) FROM workflow_tasks WHERE prescription_id = ? AND type = 'APPROVAL'",
                    Int::class.java,
                    prescriptionId,
                ) shouldBe
                    1
            }
            jdbc.queryForObject("SELECT count(*) FROM processed_messages WHERE event_id = ?", Int::class.java, eventId) shouldBe 1
            jdbc.update("UPDATE workflow_tasks SET status = 'COMPLETED' WHERE prescription_id = ?", prescriptionId)
        }
        test("unsupported event version reaches the dead-letter queue without an inbox claim") {
            val eventId = UUID.randomUUID()
            val event = WorkflowEvent(eventId, UUID.randomUUID(), "prescription.stock.reserved", Instant.now(), 2)
            val properties =
                MessageProperties().apply {
                    setMessageId(eventId.toString())
                    contentType = MessageProperties.CONTENT_TYPE_JSON
                }
            amqp.send("pharmacy.events", "prescription.stock.reserved", Message(mapper.writeValueAsBytes(event), properties))
            val dead = amqp.receive("pharmacy.approval.dlq", 15000) ?: error("Unsupported event did not reach the dead-letter queue")
            dead.messageProperties.messageId shouldBe eventId.toString()
            jdbc.queryForObject("SELECT count(*) FROM processed_messages WHERE event_id = ?", Int::class.java, eventId) shouldBe 0
        }
        test("staff rejection through HTTP releases stock once") {
            val medicationId =
                jdbc.queryForObject(
                    "INSERT INTO medications(name, available_stock) VALUES ('Reject item', 10) RETURNING id",
                    Long::class.java,
                )!!
            val body = """{"items":[{"medicationId":$medicationId,"quantity":3}]}"""
            val created = post("/api/prescriptions", body, UUID.randomUUID().toString())
            created.statusCode() shouldBe 201
            val prescriptionId = mapper.readTree(created.body()).get("id").asString()
            relay.relay()
            eventually(10.seconds) { mapper.readTree(get("/api/staff/tasks?type=APPROVAL").body()).size() shouldBe 1 }
            post("/api/prescriptions/$prescriptionId/reject").statusCode() shouldBe 200
            post("/api/prescriptions/$prescriptionId/reject").statusCode() shouldBe 409
            jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, medicationId) shouldBe 10
        }
        test("out-of-stock HTTP outcome is replayed without an approval task") {
            val medicationId =
                jdbc.queryForObject(
                    "INSERT INTO medications(name, available_stock) VALUES ('Unavailable item', 1) RETURNING id",
                    Long::class.java,
                )!!
            val key = UUID.randomUUID().toString()
            val body = """{"items":[{"medicationId":$medicationId,"quantity":2}]}"""
            val created = post("/api/prescriptions", body, key)
            created.statusCode() shouldBe 201
            val response = mapper.readTree(created.body())
            response.get("status").asString() shouldBe "OUT_OF_STOCK"
            mapper.readTree(post("/api/prescriptions", body, key).body()) shouldBe response
            val id = UUID.fromString(response.get("id").asString())
            jdbc.queryForObject("SELECT count(*) FROM workflow_tasks WHERE prescription_id = ?", Int::class.java, id) shouldBe 0
            jdbc.queryForObject("SELECT available_stock FROM medications WHERE id = ?", Int::class.java, medicationId) shouldBe 1
        }
        test("consumer commit failure prevents acknowledgement and permits dead-letter replay") {
            jdbc.execute("CREATE TABLE task_failure_flags (prescription_id UUID PRIMARY KEY)")
            jdbc.execute(
                """CREATE FUNCTION fail_flagged_task_commit() RETURNS trigger LANGUAGE plpgsql AS $$
            BEGIN
              IF EXISTS (SELECT 1 FROM task_failure_flags WHERE prescription_id = NEW.prescription_id) THEN
                RAISE EXCEPTION 'simulated task commit failure';
              END IF;
              RETURN NEW;
            END $$""",
            )
            jdbc.execute(
                "CREATE CONSTRAINT TRIGGER fail_flagged_task AFTER INSERT ON workflow_tasks DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION fail_flagged_task_commit()",
            )
            val medicationId =
                jdbc.queryForObject(
                    "INSERT INTO medications(name, available_stock) VALUES ('Commit failure item', 10) RETURNING id",
                    Long::class.java,
                )!!
            val body = """{"items":[{"medicationId":$medicationId,"quantity":1}]}"""
            val created = post("/api/prescriptions", body, UUID.randomUUID().toString())
            val id = UUID.fromString(mapper.readTree(created.body()).get("id").asString())
            val eventId = jdbc.queryForObject("SELECT event_id FROM outbox_events WHERE aggregate_id = ?", UUID::class.java, id)!!
            jdbc.update("INSERT INTO task_failure_flags(prescription_id) VALUES (?)", id)
            relay.relay()
            val dead = amqp.receive("pharmacy.approval.dlq", 15000) ?: error("Commit failure was not dead-lettered")
            dead.messageProperties.messageId shouldBe eventId.toString()
            jdbc.queryForObject("SELECT count(*) FROM processed_messages WHERE event_id = ?", Int::class.java, eventId) shouldBe 0
            jdbc.queryForObject("SELECT count(*) FROM workflow_tasks WHERE prescription_id = ?", Int::class.java, id) shouldBe 0
            jdbc.update("DELETE FROM task_failure_flags WHERE prescription_id = ?", id)
            amqp.send("pharmacy.events", "prescription.stock.reserved", dead)
            eventually(10.seconds) {
                jdbc.queryForObject("SELECT count(*) FROM workflow_tasks WHERE prescription_id = ?", Int::class.java, id) shouldBe
                    1
            }
            jdbc.queryForObject("SELECT count(*) FROM processed_messages WHERE event_id = ?", Int::class.java, eventId) shouldBe 1
        }
    })
