package com.pharmacyflow.prescription.application.port.outbound

import com.pharmacyflow.prescription.application.model.CreatePrescriptionResult
import com.pharmacyflow.prescription.domain.PrescriptionLine
import java.util.UUID

/** Provides transactional prescription creation and persistent idempotency. */
interface PrescriptionCreationPort {
    fun create(
        key: UUID,
        hash: String,
        items: List<PrescriptionLine>,
    ): CreatePrescriptionResult
}
