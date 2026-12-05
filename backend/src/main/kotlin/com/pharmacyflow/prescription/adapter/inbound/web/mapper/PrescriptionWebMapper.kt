package com.pharmacyflow.prescription.adapter.inbound.web.mapper

import com.pharmacyflow.prescription.adapter.inbound.web.dto.CreatePrescriptionRequest
import com.pharmacyflow.prescription.adapter.inbound.web.dto.CreatePrescriptionResponse
import com.pharmacyflow.prescription.adapter.inbound.web.dto.PrescriptionItemRequest
import com.pharmacyflow.prescription.application.model.CreatePrescriptionCommand
import com.pharmacyflow.prescription.application.model.CreatePrescriptionResult
import com.pharmacyflow.prescription.domain.PrescriptionLine
import org.mapstruct.Mapper
import org.mapstruct.Mapping

/** Generates structural mappings between HTTP contracts and application values. */
@Mapper(componentModel = "spring")
interface PrescriptionWebMapper {
    fun line(item: PrescriptionItemRequest): PrescriptionLine

    @Mapping(target = "copy", ignore = true)
    fun command(request: CreatePrescriptionRequest): CreatePrescriptionCommand

    fun response(result: CreatePrescriptionResult): CreatePrescriptionResponse
}
