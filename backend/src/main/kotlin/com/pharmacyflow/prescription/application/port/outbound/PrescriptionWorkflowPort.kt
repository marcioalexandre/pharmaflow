package com.pharmacyflow.prescription.application.port.outbound

import com.pharmacyflow.prescription.application.model.MedicationResult
import com.pharmacyflow.prescription.application.model.PrescriptionResult
import com.pharmacyflow.prescription.application.model.TaskResult
import com.pharmacyflow.prescription.application.model.TaskType
import com.pharmacyflow.prescription.application.model.TrackingResult
import com.pharmacyflow.prescription.domain.PrescriptionStatus
import java.util.UUID

/** Defines transactional workflow changes and read queries implemented by persistence. */
interface PrescriptionWorkflowPort {
    fun lockStatus(id: UUID): PrescriptionStatus

    fun lockOpenTask(
        id: UUID,
        type: TaskType,
    ): UUID?

    fun releaseStock(id: UUID)

    fun updateStatus(
        id: UUID,
        status: PrescriptionStatus,
    )

    fun completeTask(id: UUID)

    fun appendEvent(
        id: UUID,
        eventType: String,
    )

    fun catalog(): List<MedicationResult>

    fun prescription(id: UUID): PrescriptionResult

    fun tracking(token: UUID): TrackingResult

    fun tasks(type: TaskType): List<TaskResult>

    fun calledTickets(): List<Long>
}
