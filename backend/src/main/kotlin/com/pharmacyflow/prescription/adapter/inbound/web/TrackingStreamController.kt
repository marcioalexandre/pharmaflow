package com.pharmacyflow.prescription.adapter.inbound.web

import com.pharmacyflow.prescription.adapter.inbound.web.mapper.WorkflowWebMapper
import com.pharmacyflow.prescription.application.usecase.PrescriptionWorkflowService
import jakarta.annotation.PreDestroy
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** Streams authoritative snapshots with periodic reconciliation for private tracking. */
@RestController
class TrackingStreamController(
    private val service: PrescriptionWorkflowService,
    private val mapper: WorkflowWebMapper,
) {
    private val executor = Executors.newScheduledThreadPool(2)

    /** Starts a stream after verifying the private token and sends current and later snapshots. */
    @GetMapping("/api/tracking/{token}/events", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun events(
        @PathVariable token: UUID,
    ): ResponseEntity<SseEmitter> {
        val first = service.tracking(token)
        val emitter = SseEmitter(0L)
        val version = AtomicLong(first.version)
        emitter.send(
            SseEmitter
                .event()
                .name("status")
                .id(first.version.toString())
                .data(mapper.tracking(first)),
        )
        val future =
            executor.scheduleWithFixedDelay({
                try {
                    val snapshot = service.tracking(token)
                    if (snapshot.version > version.get()) {
                        emitter.send(
                            SseEmitter
                                .event()
                                .name("status")
                                .id(snapshot.version.toString())
                                .data(mapper.tracking(snapshot)),
                        )
                        version.set(snapshot.version)
                    } else {
                        emitter.send(SseEmitter.event().comment("heartbeat"))
                    }
                } catch (_: Exception) {
                    emitter.complete()
                }
            }, 5, 5, TimeUnit.SECONDS)
        emitter.onCompletion { future.cancel(false) }
        emitter.onTimeout { future.cancel(false) }
        emitter.onError { future.cancel(false) }
        return ResponseEntity
            .ok()
            .header(
                "Cache-Control",
                "no-store",
            ).header("Referrer-Policy", "no-referrer")
            .header("X-Accel-Buffering", "no")
            .body(emitter)
    }

    /** Releases stream workers when the application stops. */
    @PreDestroy fun shutdown() {
        executor.shutdownNow()
    }
}
