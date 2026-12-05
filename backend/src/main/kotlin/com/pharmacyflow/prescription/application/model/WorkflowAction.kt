package com.pharmacyflow.prescription.application.model

import com.pharmacyflow.prescription.domain.PrescriptionStatus

/** The human task stages routed through the workflow. */
enum class TaskType { APPROVAL, PACKAGING, DELIVERY }

/** The business actions staff can perform on a prescription. */
enum class WorkflowAction(
    val expected: PrescriptionStatus,
    val next: PrescriptionStatus,
    val task: TaskType,
    val completeTask: Boolean,
    val eventType: String?,
) {
    APPROVE(PrescriptionStatus.PENDING_APPROVAL, PrescriptionStatus.APPROVED, TaskType.APPROVAL, true, "prescription.approved"),
    REJECT(PrescriptionStatus.PENDING_APPROVAL, PrescriptionStatus.REJECTED, TaskType.APPROVAL, true, null),
    START_PACKAGING(PrescriptionStatus.APPROVED, PrescriptionStatus.PACKAGING, TaskType.PACKAGING, false, null),
    COMPLETE_PACKAGING(
        PrescriptionStatus.PACKAGING,
        PrescriptionStatus.READY_FOR_PICKUP,
        TaskType.PACKAGING,
        true,
        "prescription.packaged",
    ),
    CALL(PrescriptionStatus.READY_FOR_PICKUP, PrescriptionStatus.CALLED, TaskType.DELIVERY, false, null),
    DELIVER(PrescriptionStatus.CALLED, PrescriptionStatus.DELIVERED, TaskType.DELIVERY, true, null),
}
