package com.pharmacyflow.prescription.application.model

import com.pharmacyflow.prescription.domain.PrescriptionLine
import com.pharmacyflow.prescription.domain.PrescriptionStatus
import java.util.UUID

/** A transport-independent request to create a prescription. */
data class CreatePrescriptionCommand(
    val items: List<PrescriptionLine>,
)

/** The original creation result, including the private tracking token. */
data class CreatePrescriptionResult(
    val id: UUID,
    val ticketNumber: Long,
    val trackingToken: UUID,
    val status: PrescriptionStatus,
)
