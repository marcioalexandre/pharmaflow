package com.pharmacyflow.prescription.adapter.inbound.web

import com.pharmacyflow.prescription.adapter.inbound.web.dto.TrackingResponse
import com.pharmacyflow.prescription.adapter.inbound.web.mapper.WorkflowWebMapper
import com.pharmacyflow.prescription.application.usecase.PrescriptionWorkflowService
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** Exposes the patient-safe authoritative tracking snapshot for a private token. */
@RestController
@RequestMapping("/api/tracking")
class TrackingController(
    private val service: PrescriptionWorkflowService,
    private val mapper: WorkflowWebMapper,
) {
    /** Returns the current status without cacheable or referrer-leaking response headers. */
    @GetMapping("/{token}")
    fun tracking(
        @PathVariable token: UUID,
    ): ResponseEntity<TrackingResponse> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .header("Referrer-Policy", "no-referrer")
            .body(mapper.tracking(service.tracking(token)))
}
