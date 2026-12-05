package com.pharmacyflow.prescription.adapter.outbound.persistence

import com.pharmacyflow.infrastructure.persistence.entity.MedicationEntity
import com.pharmacyflow.infrastructure.persistence.entity.PrescriptionEntity
import com.pharmacyflow.infrastructure.persistence.entity.PrescriptionItemEntity
import com.pharmacyflow.infrastructure.persistence.entity.PrescriptionItemId
import com.pharmacyflow.infrastructure.persistence.entity.StatusHistoryEntity
import com.pharmacyflow.infrastructure.persistence.entity.WorkflowTaskEntity
import com.pharmacyflow.prescription.application.exception.PrescriptionNotFoundException
import com.pharmacyflow.prescription.application.model.MedicationResult
import com.pharmacyflow.prescription.application.model.PrescriptionResult
import com.pharmacyflow.prescription.application.model.StaffItemResult
import com.pharmacyflow.prescription.application.model.TaskResult
import com.pharmacyflow.prescription.application.model.TaskType
import com.pharmacyflow.prescription.application.model.TrackingResult
import com.pharmacyflow.prescription.application.port.outbound.PrescriptionWorkflowPort
import com.pharmacyflow.prescription.domain.PrescriptionStatus
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID

/** Persists guarded workflow changes and provides detached read models. */
@Repository
class PrescriptionWorkflowAdapter(
    private val em: EntityManager,
    private val jdbc: JdbcTemplate,
    private val json: ObjectMapper,
) : PrescriptionWorkflowPort {
    /** Locks and reads the authoritative current state. */
    override fun lockStatus(id: UUID): PrescriptionStatus =
        PrescriptionStatus.valueOf(
            (em.find(PrescriptionEntity::class.java, id, LockModeType.PESSIMISTIC_WRITE) ?: throw PrescriptionNotFoundException()).status,
        )

    /** Locks the open task required by an action. */
    override fun lockOpenTask(
        id: UUID,
        type: TaskType,
    ): UUID? =
        em
            .createQuery(
                "select t from WorkflowTaskEntity t where t.prescriptionId = :id and t.type = :type and t.status = 'OPEN'",
                WorkflowTaskEntity::class.java,
            ).setParameter("id", id)
            .setParameter("type", type.name)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .resultList
            .singleOrNull()
            ?.id

    /** Restores the prescription's reserved inventory in deterministic order. */
    override fun releaseStock(id: UUID) {
        val items =
            em
                .createQuery(
                    "select i from PrescriptionItemEntity i where i.id.prescriptionId = :id order by i.id.medicationId",
                    PrescriptionItemEntity::class.java,
                ).setParameter("id", id)
                .resultList
        items.forEach { item ->
            val medication =
                em.find(MedicationEntity::class.java, item.id.medicationId, LockModeType.PESSIMISTIC_WRITE)
                    ?: error("Medication is unavailable")
            medication.availableStock = Math.addExact(medication.availableStock, item.quantity)
        }
    }

    /** Updates the locked prescription and appends its history entry. */
    override fun updateStatus(
        id: UUID,
        status: PrescriptionStatus,
    ) {
        val prescription = em.find(PrescriptionEntity::class.java, id) ?: throw PrescriptionNotFoundException()
        prescription.status = status.name
        prescription.version += 1
        prescription.updatedAt = Instant.now()
        em.persist(StatusHistoryEntity(prescriptionId = id, status = status.name))
    }

    /** Completes the task locked by the use case. */
    override fun completeTask(id: UUID) {
        val task = em.find(WorkflowTaskEntity::class.java, id) ?: error("Task is unavailable")
        task.status = "COMPLETED"
    }

    /** Appends a stable workflow event to the current transaction's outbox. */
    override fun appendEvent(
        id: UUID,
        eventType: String,
    ) {
        val eventId = UUID.randomUUID()
        val payload =
            mapOf(
                "eventId" to eventId,
                "prescriptionId" to id,
                "eventType" to eventType,
                "occurredAt" to Instant.now(),
                "schemaVersion" to 1,
            )
        jdbc.update(
            "INSERT INTO outbox_events(event_id, aggregate_id, event_type, payload) VALUES (?, ?, ?, CAST(? AS jsonb))",
            eventId,
            id,
            eventType,
            json.writeValueAsString(payload),
        )
    }

    /** Reads medications and stock from the database. */
    @Transactional(readOnly = true)
    override fun catalog(): List<MedicationResult> =
        em
            .createQuery("select m from MedicationEntity m order by m.name", MedicationEntity::class.java)
            .resultList
            .map { MedicationResult(it.id!!, it.name, it.description, it.availableStock) }

    /** Reads a staff-facing prescription. */
    @Transactional(readOnly = true)
    override fun prescription(id: UUID): PrescriptionResult =
        result(em.find(PrescriptionEntity::class.java, id) ?: throw PrescriptionNotFoundException())

    /** Looks up only the patient-safe tracking projection. */
    @Transactional(readOnly = true)
    override fun tracking(token: UUID): TrackingResult {
        val p =
            em
                .createQuery("select p from PrescriptionEntity p where p.trackingToken = :token", PrescriptionEntity::class.java)
                .setParameter("token", token)
                .resultList
                .singleOrNull() ?: throw PrescriptionNotFoundException()
        return TrackingResult(p.ticketNumber, PrescriptionStatus.valueOf(p.status), p.version, p.updatedAt)
    }

    /** Reads open tasks with their associated staff-facing prescriptions. */
    @Transactional(readOnly = true)
    override fun tasks(type: TaskType): List<TaskResult> =
        em
            .createQuery(
                "select t from WorkflowTaskEntity t where t.type = :type and t.status = 'OPEN' order by t.createdAt",
                WorkflowTaskEntity::class.java,
            ).setParameter("type", type.name)
            .resultList
            .map { task ->
                val p = em.find(PrescriptionEntity::class.java, task.prescriptionId) ?: throw PrescriptionNotFoundException()
                TaskResult(task.id, type, result(p))
            }

    /** Reads only ticket numbers whose prescriptions are currently called. */
    @Transactional(readOnly = true)
    override fun calledTickets(): List<Long> =
        em
            .createQuery(
                "select p.ticketNumber from PrescriptionEntity p where p.status = 'CALLED' order by p.ticketNumber",
                java.lang.Long::class.java,
            ).resultList
            .map {
                it.toLong()
            }

    private fun result(p: PrescriptionEntity): PrescriptionResult {
        val items =
            em
                .createQuery(
                    "select i from PrescriptionItemEntity i where i.id.prescriptionId = :id order by i.id.medicationId",
                    PrescriptionItemEntity::class.java,
                ).setParameter("id", p.id)
                .resultList
                .map { item ->
                    val medication = em.find(MedicationEntity::class.java, item.id.medicationId) ?: error("Medication is unavailable")
                    StaffItemResult(item.id.medicationId, medication.name, item.quantity)
                }
        return PrescriptionResult(p.id, p.ticketNumber, PrescriptionStatus.valueOf(p.status), p.version, p.updatedAt, items)
    }
}
