package com.pharmacyflow

import com.pharmacyflow.infrastructure.mapping.MappingSmokeCommand
import com.pharmacyflow.infrastructure.mapping.MappingSmokeDto
import com.pharmacyflow.infrastructure.mapping.MappingSmokeMapper
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.mapstruct.factory.Mappers
import tools.jackson.module.kotlin.jacksonObjectMapper
import tools.jackson.module.kotlin.readValue

/** Verifies Kotest discovery, immutable DTO JSON and generated mapping. */
class MappingSmokeTest :
    FunSpec({
        test("DTO round trips and maps to the application command") {
            val dto = MappingSmokeDto("Example", 2)
            val json = jacksonObjectMapper().writeValueAsString(dto)
            jacksonObjectMapper().readValue<MappingSmokeDto>(json) shouldBe dto
            Mappers.getMapper(MappingSmokeMapper::class.java).toCommand(dto) shouldBe MappingSmokeCommand("Example", 2)
        }
    })
