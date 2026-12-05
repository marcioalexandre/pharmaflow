package com.pharmacyflow.infrastructure.config

import com.pharmacyflow.prescription.application.port.outbound.PrescriptionCreationPort
import com.pharmacyflow.prescription.application.port.outbound.PrescriptionWorkflowPort
import com.pharmacyflow.prescription.application.port.outbound.TransactionBoundary
import com.pharmacyflow.prescription.application.usecase.CreatePrescriptionService
import com.pharmacyflow.prescription.application.usecase.PrescriptionWorkflowService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Wires framework-independent application use cases to their outbound ports. */
@Configuration
class PrescriptionBeans {
    @Bean
    fun createPrescriptionService(port: PrescriptionCreationPort) = CreatePrescriptionService(port)

    @Bean
    fun prescriptionWorkflowService(
        port: PrescriptionWorkflowPort,
        transactions: TransactionBoundary,
    ) = PrescriptionWorkflowService(port, transactions)
}
