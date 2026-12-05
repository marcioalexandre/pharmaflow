package com.pharmacyflow

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/** Entry point for the pharmacy workflow application. */
@SpringBootApplication
class PharmacyFlowApplication

fun main(args: Array<String>) {
    runApplication<PharmacyFlowApplication>(*args)
}
