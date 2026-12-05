package com.pharmacyflow.infrastructure.persistence.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.io.Serializable
import java.time.Instant
import java.util.UUID

/** Stores a prescription independently of its domain and HTTP representations. */
@Entity
@Table(name = "prescriptions")
class PrescriptionEntity(
    @Id var id: UUID = UUID.randomUUID(),
    @Column(name = "ticket_number", nullable = false) var ticketNumber: Long = 0,
    @Column(name = "tracking_token", nullable = false) var trackingToken: UUID = UUID.randomUUID(),
    @Column(nullable = false, length = 32) var status: String = "",
    @Column(nullable = false) var version: Long = 0,
    @Column(name = "created_at", nullable = false) var createdAt: Instant = Instant.now(),
    @Column(name = "updated_at", nullable = false) var updatedAt: Instant = Instant.now(),
)

/** Composite identity of a prescribed medication line. */
@Embeddable
data class PrescriptionItemId(
    @Column(name = "prescription_id") var prescriptionId: UUID = UUID(0, 0),
    @Column(name = "medication_id") var medicationId: Long = 0,
) : Serializable

/** Stores one medication and its prescribed quantity. */
@Entity
@Table(name = "prescription_items")
class PrescriptionItemEntity(
    @EmbeddedId var id: PrescriptionItemId = PrescriptionItemId(),
    @Column(nullable = false) var quantity: Int = 0,
)

/** Stores one committed prescription status change. */
@Entity
@Table(name = "status_history")
class StatusHistoryEntity(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    @Column(name = "prescription_id", nullable = false) var prescriptionId: UUID = UUID(0, 0),
    @Column(nullable = false, length = 32) var status: String = "",
    @Column(name = "created_at", nullable = false) var createdAt: Instant = Instant.now(),
)

/** Stores a durable human task created by a workflow consumer. */
@Entity
@Table(name = "workflow_tasks")
class WorkflowTaskEntity(
    @Id var id: UUID = UUID.randomUUID(),
    @Column(name = "prescription_id", nullable = false) var prescriptionId: UUID = UUID(0, 0),
    @Column(nullable = false, length = 32) var type: String = "",
    @Column(nullable = false, length = 32) var status: String = "OPEN",
    @Column(name = "created_at", nullable = false) var createdAt: Instant = Instant.now(),
)
