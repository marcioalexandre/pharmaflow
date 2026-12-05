package com.pharmacyflow.prescription.adapter.inbound.web.mapper

import com.pharmacyflow.prescription.adapter.inbound.web.dto.MedicationResponse
import com.pharmacyflow.prescription.adapter.inbound.web.dto.StaffPrescriptionResponse
import com.pharmacyflow.prescription.adapter.inbound.web.dto.TaskResponse
import com.pharmacyflow.prescription.adapter.inbound.web.dto.TrackingResponse
import com.pharmacyflow.prescription.application.model.MedicationResult
import com.pharmacyflow.prescription.application.model.PrescriptionResult
import com.pharmacyflow.prescription.application.model.TaskResult
import com.pharmacyflow.prescription.application.model.TrackingResult
import org.mapstruct.Mapper

/** Generates mappings from application results into HTTP response contracts. */
@Mapper(componentModel = "spring")
interface WorkflowWebMapper {
    fun medication(value: MedicationResult): MedicationResponse

    fun prescription(value: PrescriptionResult): StaffPrescriptionResponse

    fun task(value: TaskResult): TaskResponse

    fun tracking(value: TrackingResult): TrackingResponse
}
