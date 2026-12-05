package com.pharmacyflow.prescription.adapter.outbound.persistence

import com.pharmacyflow.infrastructure.persistence.entity.MedicationEntity
import com.pharmacyflow.infrastructure.persistence.entity.PrescriptionEntity
import com.pharmacyflow.infrastructure.persistence.entity.PrescriptionItemEntity
import com.pharmacyflow.infrastructure.persistence.entity.PrescriptionItemId
import com.pharmacyflow.infrastructure.persistence.entity.StatusHistoryEntity
import com.pharmacyflow.infrastructure.persistence.entity.WorkflowTaskEntity
import com.pharmacyflow.prescription.adapter.outbound.persistence.mapper.PrescriptionPersistenceMapper
import com.pharmacyflow.prescription.application.exception.IdempotencyConflictException
import com.pharmacyflow.prescription.application.model.CreatePrescriptionResult
import com.pharmacyflow.prescription.application.port.outbound.PrescriptionCreationPort
import com.pharmacyflow.prescription.domain.Medication
import com.pharmacyflow.prescription.domain.PrescriptionLine
import com.pharmacyflow.prescription.domain.PrescriptionStatus
import com.pharmacyflow.prescription.domain.exception.InvalidPrescriptionException
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID

/** Implements creation, stock locking and idempotency in one PostgreSQL transaction. */
@Repository
class PrescriptionCreationAdapter(
    private val jdbc: JdbcTemplate,
    private val entityManager: EntityManager,
    private val json: ObjectMapper,
    private val mapper: PrescriptionPersistenceMapper,
) : PrescriptionCreationPort {
    /** Claims the key, locks stock in order and commits the original result with its business effects. */
    @Transactional
    override fun create(
        key: UUID,
        hash: String,
        items: List<PrescriptionLine>,
    ): CreatePrescriptionResult {
        val inserted =
            jdbc.update(
                "INSERT INTO idempotency_keys(scope, idempotency_key, request_hash) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                "prescription.create",
                key,
                hash,
            )
        if (inserted == 0) {
            val stored =
                jdbc.queryForObject(
                    "SELECT request_hash, response_body::text FROM idempotency_keys WHERE scope = ? AND idempotency_key = ?",
                    { rs, _ -> rs.getString(1) to rs.getString(2) },
                    "prescription.create",
                    key,
                ) ?: error("Idempotency record is unavailable")
            if (stored.first != hash) throw IdempotencyConflictException()
            return json.readValue(stored.second ?: error("Incomplete idempotency record"), CreatePrescriptionResult::class.java)
        }
        val medications =
            items.map { item ->
                entityManager.find(MedicationEntity::class.java, item.medicationId, LockModeType.PESSIMISTIC_WRITE)
                    ?: throw InvalidPrescriptionException("A medication is unknown.")
            }
        val sufficient = items.indices.all { medications[it].availableStock >= items[it].quantity }
        val status = if (sufficient) PrescriptionStatus.PENDING_APPROVAL else PrescriptionStatus.OUT_OF_STOCK
        val id = UUID.randomUUID()
        val token = UUID.randomUUID()
        val ticket = jdbc.queryForObject("SELECT nextval('ticket_number_seq')", Long::class.java) ?: error("Ticket creation failed")
        val entity = PrescriptionEntity(id = id, ticketNumber = ticket, trackingToken = token, status = status.name)
        entityManager.persist(entity)
        entityManager.flush()
        items.forEachIndexed { index, item ->
            entityManager.persist(PrescriptionItemEntity(PrescriptionItemId(id, item.medicationId), item.quantity))
            if (sufficient) {
                val medication = medications[index]
                medication.availableStock =
                    Medication.restore(item.medicationId, medication.availableStock).reserve(item.quantity).availableStock
            }
        }
        entityManager.persist(StatusHistoryEntity(prescriptionId = id, status = PrescriptionStatus.RECEIVED.name))
        entityManager.persist(StatusHistoryEntity(prescriptionId = id, status = status.name))
        if (sufficient) {
            val eventId = UUID.randomUUID()
            val event =
                mapOf(
                    "eventId" to eventId,
                    "prescriptionId" to id,
                    "eventType" to "prescription.stock.reserved",
                    "occurredAt" to Instant.now(),
                    "schemaVersion" to 1,
                )
            jdbc.update(
                "INSERT INTO outbox_events(event_id, aggregate_id, event_type, payload) VALUES (?, ?, ?, CAST(? AS jsonb))",
                eventId,
                id,
                "prescription.stock.reserved",
                json.writeValueAsString(event),
            )
        }
        val result = mapper.result(entity)
        jdbc.update(
            "UPDATE idempotency_keys SET resource_id = ?, response_status = ?, response_body = CAST(? AS jsonb) WHERE scope = ? AND idempotency_key = ?",
            id,
            201,
            json.writeValueAsString(result),
            "prescription.create",
            key,
        )
        return result
    }
}
