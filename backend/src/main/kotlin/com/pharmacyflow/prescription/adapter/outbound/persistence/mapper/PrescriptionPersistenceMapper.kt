package com.pharmacyflow.prescription.adapter.outbound.persistence.mapper

import com.pharmacyflow.infrastructure.persistence.entity.PrescriptionEntity
import com.pharmacyflow.prescription.application.model.CreatePrescriptionResult
import org.mapstruct.Mapper

/** Maps stored prescription fields into the application creation result. */
@Mapper(componentModel = "spring")
interface PrescriptionPersistenceMapper {
    fun result(entity: PrescriptionEntity): CreatePrescriptionResult
}
