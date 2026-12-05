package com.pharmacyflow.prescription.adapter.inbound.web

import com.pharmacyflow.prescription.adapter.inbound.web.dto.WaitingRoomResponse
import com.pharmacyflow.prescription.adapter.inbound.web.mapper.WorkflowWebMapper
import com.pharmacyflow.prescription.application.model.TaskType
import com.pharmacyflow.prescription.application.model.WorkflowAction
import com.pharmacyflow.prescription.application.usecase.PrescriptionWorkflowService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** Exposes staff, catalog and public waiting-room operations. */
@RestController
@RequestMapping("/api")
class WorkflowController(
    private val service: PrescriptionWorkflowService,
    private val mapper: WorkflowWebMapper,
) {
    /** Lists the medication catalog for staff prescription entry. */
    @GetMapping("/medications")
    fun medications() = service.catalog().map(mapper::medication)

    /** Returns an individual staff-facing prescription. */
    @GetMapping("/prescriptions/{id}")
    fun prescription(
        @PathVariable id: UUID,
    ) = mapper.prescription(service.prescription(id))

    /** Returns open tasks for a staff role. */
    @GetMapping("/staff/tasks")
    fun tasks(
        @RequestParam type: TaskType,
    ) = service.tasks(type).map(mapper::task)

    /** Approves an open approval task. */
    @PostMapping("/prescriptions/{id}/approve")
    fun approve(
        @PathVariable id: UUID,
    ) = apply(id, WorkflowAction.APPROVE)

    /** Rejects an open approval and restores its stock. */
    @PostMapping("/prescriptions/{id}/reject")
    fun reject(
        @PathVariable id: UUID,
    ) = apply(id, WorkflowAction.REJECT)

    /** Starts an open packaging task. */
    @PostMapping("/prescriptions/{id}/start-packaging")
    fun start(
        @PathVariable id: UUID,
    ) = apply(id, WorkflowAction.START_PACKAGING)

    /** Completes preparation and routes delivery. */
    @PostMapping("/prescriptions/{id}/complete-packaging")
    fun complete(
        @PathVariable id: UUID,
    ) = apply(id, WorkflowAction.COMPLETE_PACKAGING)

    /** Calls a ticket to the counter. */
    @PostMapping("/prescriptions/{id}/call")
    fun call(
        @PathVariable id: UUID,
    ) = apply(id, WorkflowAction.CALL)

    /** Confirms physical handover. */
    @PostMapping("/prescriptions/{id}/deliver")
    fun deliver(
        @PathVariable id: UUID,
    ) = apply(id, WorkflowAction.DELIVER)

    /** Lists public called ticket numbers only. */
    @GetMapping("/waiting-room")
    fun waitingRoom() = WaitingRoomResponse(service.calledTickets())

    private fun apply(
        id: UUID,
        action: WorkflowAction,
    ) = mapper.prescription(service.apply(id, action))
}
