package com.pharmacyflow.prescription.adapter.inbound.web.dto

import java.util.UUID

/** An immutable medication line in a creation request. */
data class PrescriptionItemRequest(
    val medicationId: Long,
    val quantity: Int,
)

/** An immutable request containing the prescription's medication lines. */
data class CreatePrescriptionRequest(
    val items: List<PrescriptionItemRequest>,
)

/** The original creation response; its tracking token must remain private. */
data class CreatePrescriptionResponse(
    val id: UUID,
    val ticketNumber: Long,
    val trackingToken: UUID,
    val status: String,
)
