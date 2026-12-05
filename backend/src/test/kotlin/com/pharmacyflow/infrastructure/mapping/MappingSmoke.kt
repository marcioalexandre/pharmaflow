package com.pharmacyflow.infrastructure.mapping

import org.mapstruct.Mapper

/** A small immutable transport contract used to verify generated mapping. */
data class MappingSmokeDto(
    val name: String,
    val quantity: Int,
)

/** An application value kept independent of transport representation. */
data class MappingSmokeCommand(
    val name: String,
    val quantity: Int,
)

/** Generates the structural mapping at the transport boundary. */
@Mapper
interface MappingSmokeMapper {
    fun toCommand(dto: MappingSmokeDto): MappingSmokeCommand
}
