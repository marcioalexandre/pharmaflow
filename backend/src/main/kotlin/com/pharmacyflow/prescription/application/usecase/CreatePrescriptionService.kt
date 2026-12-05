package com.pharmacyflow.prescription.application.usecase

import com.pharmacyflow.prescription.application.model.CreatePrescriptionCommand
import com.pharmacyflow.prescription.application.model.CreatePrescriptionResult
import com.pharmacyflow.prescription.application.port.outbound.PrescriptionCreationPort
import com.pharmacyflow.prescription.domain.PrescriptionItem
import com.pharmacyflow.prescription.domain.exception.InvalidPrescriptionException
import java.security.MessageDigest
import java.util.UUID

/** Coordinates validation and canonical hashing before the atomic creation operation. */
class CreatePrescriptionService(
    private val creation: PrescriptionCreationPort,
) {
    /** Creates or replays the original result for the given idempotency key. */
    fun create(
        key: UUID,
        command: CreatePrescriptionCommand,
    ): CreatePrescriptionResult {
        val items = command.items.toList()
        if (items.isEmpty() || items.any { it.medicationId <= 0 || it.quantity <= 0 }) {
            throw InvalidPrescriptionException("Provide at least one medication with a positive quantity.")
        }
        if (items.map { it.medicationId }.toSet().size != items.size) {
            throw InvalidPrescriptionException("A medication may appear only once.")
        }
        items.forEach { PrescriptionItem.create(it.medicationId, it.quantity) }
        val sorted = items.sortedBy { it.medicationId }
        val canonical = sorted.joinToString(";") { "${it.medicationId}:${it.quantity}" }
        val hash =
            MessageDigest
                .getInstance("SHA-256")
                .digest(canonical.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        return creation.create(key, hash, sorted)
    }
}
