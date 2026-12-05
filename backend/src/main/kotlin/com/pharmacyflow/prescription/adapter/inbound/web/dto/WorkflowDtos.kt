package com.pharmacyflow.prescription.adapter.inbound.web.dto

import java.time.Instant
import java.util.UUID

/** An inventory catalog entry for pharmacy staff. */
data class MedicationResponse(
    val id: Long,
    val name: String,
    val description: String,
    val availableStock: Int,
)

/** A medication line in a staff-facing prescription. */
data class StaffItemResponse(
    val medicationId: Long,
    val name: String,
    val quantity: Int,
)

/** A staff-facing prescription and its current status. */
data class StaffPrescriptionResponse(
    val id: UUID,
    val ticketNumber: Long,
    val status: String,
    val version: Long,
    val updatedAt: Instant,
    val items: List<StaffItemResponse>,
)

/** A durable open staff task. */
data class TaskResponse(
    val id: UUID,
    val type: String,
    val prescription: StaffPrescriptionResponse,
)

/** A patient-safe status snapshot with no internal identifier or medication details. */
data class TrackingResponse(
    val ticketNumber: Long,
    val status: String,
    val version: Long,
    val updatedAt: Instant,
)

/** A public list of called ticket numbers. */
data class WaitingRoomResponse(
    val tickets: List<Long>,
)
