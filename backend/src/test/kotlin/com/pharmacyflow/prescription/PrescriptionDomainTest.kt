package com.pharmacyflow.prescription

import com.pharmacyflow.prescription.application.model.CreatePrescriptionCommand
import com.pharmacyflow.prescription.application.model.CreatePrescriptionResult
import com.pharmacyflow.prescription.application.port.outbound.PrescriptionCreationPort
import com.pharmacyflow.prescription.application.usecase.CreatePrescriptionService
import com.pharmacyflow.prescription.domain.PrescriptionLine
import com.pharmacyflow.prescription.domain.PrescriptionStatus
import com.pharmacyflow.prescription.domain.exception.InvalidPrescriptionException
import com.pharmacyflow.prescription.domain.exception.InvalidTransitionException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.UUID

/** Exercises state and request invariants without Spring or infrastructure. */
class PrescriptionDomainTest :
    FunSpec({
        test("allows the intended state sequence and rejects terminal transitions") {
            val sequence =
                listOf(
                    PrescriptionStatus.RECEIVED,
                    PrescriptionStatus.PENDING_APPROVAL,
                    PrescriptionStatus.APPROVED,
                    PrescriptionStatus.PACKAGING,
                    PrescriptionStatus.READY_FOR_PICKUP,
                    PrescriptionStatus.CALLED,
                    PrescriptionStatus.DELIVERED,
                )
            sequence.zipWithNext().forEach { (from, to) -> from.transitionTo(to) shouldBe to }
            val allowed =
                sequence.zipWithNext().toSet() +
                    setOf(
                        PrescriptionStatus.RECEIVED to PrescriptionStatus.OUT_OF_STOCK,
                        PrescriptionStatus.PENDING_APPROVAL to PrescriptionStatus.REJECTED,
                    )
            PrescriptionStatus.entries.forEach { from ->
                PrescriptionStatus.entries.forEach { to ->
                    from.canTransitionTo(to) shouldBe ((from to to) in allowed)
                }
            }
            shouldThrow<InvalidTransitionException> { PrescriptionStatus.DELIVERED.transitionTo(PrescriptionStatus.CALLED) }
            shouldThrow<InvalidTransitionException> { PrescriptionStatus.REJECTED.transitionTo(PrescriptionStatus.APPROVED) }
        }
        test("canonicalizes order before hashing and rejects invalid requests") {
            val hashes = mutableListOf<String>()
            val port =
                object : PrescriptionCreationPort {
                    override fun create(
                        key: UUID,
                        hash: String,
                        items: List<PrescriptionLine>,
                    ): CreatePrescriptionResult {
                        hashes.add(hash)
                        items.map { it.medicationId } shouldBe listOf(1L, 2L)
                        return CreatePrescriptionResult(UUID.randomUUID(), 1, UUID.randomUUID(), PrescriptionStatus.PENDING_APPROVAL)
                    }
                }
            val service = CreatePrescriptionService(port)
            val first = listOf(PrescriptionLine(2, 1), PrescriptionLine(1, 2))
            service.create(UUID.randomUUID(), CreatePrescriptionCommand(first))
            service.create(UUID.randomUUID(), CreatePrescriptionCommand(first.reversed()))
            hashes[0] shouldBe hashes[1]
            shouldThrow<InvalidPrescriptionException> { service.create(UUID.randomUUID(), CreatePrescriptionCommand(emptyList())) }
            shouldThrow<InvalidPrescriptionException> {
                service.create(
                    UUID.randomUUID(),
                    CreatePrescriptionCommand(listOf(PrescriptionLine(1, 0))),
                )
            }
            shouldThrow<InvalidPrescriptionException> {
                service.create(UUID.randomUUID(), CreatePrescriptionCommand(listOf(PrescriptionLine(1, 1), PrescriptionLine(1, 2))))
            }
        }
    })
