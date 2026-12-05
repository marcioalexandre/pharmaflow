package com.pharmacyflow.prescription.application.model

import com.pharmacyflow.prescription.domain.PrescriptionStatus
import java.time.Instant
import java.util.UUID

/** A stock item available for prescription entry. */
data class MedicationResult(
    val id: Long,
    val name: String,
    val description: String,
    val availableStock: Int,
)

/** A medication line visible to pharmacy staff. */
data class StaffItemResult(
    val medicationId: Long,
    val name: String,
    val quantity: Int,
)

/** The current staff-facing view of a prescription. */
data class PrescriptionResult(
    val id: UUID,
    val ticketNumber: Long,
    val status: PrescriptionStatus,
    val version: Long,
    val updatedAt: Instant,
    val items: List<StaffItemResult>,
)

/** The limited, patient-safe tracking view. */
data class TrackingResult(
    val ticketNumber: Long,
    val status: PrescriptionStatus,
    val version: Long,
    val updatedAt: Instant,
)

/** An open durable human workflow task. */
data class TaskResult(
    val id: UUID,
    val type: TaskType,
    val prescription: PrescriptionResult,
)
