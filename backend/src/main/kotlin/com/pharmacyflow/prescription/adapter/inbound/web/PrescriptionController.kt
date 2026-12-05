package com.pharmacyflow.prescription.adapter.inbound.web

import com.pharmacyflow.prescription.adapter.inbound.web.dto.CreatePrescriptionRequest
import com.pharmacyflow.prescription.adapter.inbound.web.dto.CreatePrescriptionResponse
import com.pharmacyflow.prescription.adapter.inbound.web.mapper.PrescriptionWebMapper
import com.pharmacyflow.prescription.application.usecase.CreatePrescriptionService
import com.pharmacyflow.prescription.domain.exception.InvalidPrescriptionException
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** Exposes the idempotent prescription creation operation over HTTP. */
@RestController
@RequestMapping("/api/prescriptions")
class PrescriptionController(
    private val service: CreatePrescriptionService,
    private val mapper: PrescriptionWebMapper,
) {
    /** Returns the original creation result for retries with the same valid key and body. */
    @PostMapping
    fun create(
        @RequestHeader("Idempotency-Key") key: String,
        @RequestBody request: CreatePrescriptionRequest,
    ): ResponseEntity<CreatePrescriptionResponse> {
        val parsed =
            try {
                UUID.fromString(key).also { if (!it.toString().equals(key, ignoreCase = true)) throw IllegalArgumentException() }
            } catch (
                _: IllegalArgumentException,
            ) {
                throw InvalidPrescriptionException("Idempotency-Key must be a UUID.")
            }
        return ResponseEntity
            .status(
                HttpStatus.CREATED,
            ).cacheControl(CacheControl.noStore())
            .body(mapper.response(service.create(parsed, mapper.command(request))))
    }
}
