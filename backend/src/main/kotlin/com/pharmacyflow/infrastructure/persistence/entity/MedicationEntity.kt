package com.pharmacyflow.infrastructure.persistence.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

/** Persistence representation used to validate the medication schema. */
@Entity
@Table(name = "medications")
class MedicationEntity(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,
    @Column(nullable = false, unique = true)
    var name: String = "",
    @Column(nullable = false, columnDefinition = "text")
    var description: String = "",
    @Column(name = "available_stock", nullable = false)
    var availableStock: Int = 0,
)
