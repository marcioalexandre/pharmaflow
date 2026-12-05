package com.pharmacyflow.prescription.adapter.inbound.web.advice

import com.pharmacyflow.prescription.application.exception.IdempotencyConflictException
import com.pharmacyflow.prescription.domain.exception.InvalidPrescriptionException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MissingRequestHeaderException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/** Converts expected prescription request failures into safe HTTP responses. */
@RestControllerAdvice
class PrescriptionExceptionHandler {
    @ExceptionHandler(InvalidPrescriptionException::class)
    fun invalid(error: InvalidPrescriptionException) =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST,
            error.message ?: "Invalid request.",
        )

    @ExceptionHandler(IdempotencyConflictException::class)
    fun conflict(error: IdempotencyConflictException) =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.CONFLICT,
            error.message ?: "Conflicting request.",
        )

    @ExceptionHandler(MissingRequestHeaderException::class, HttpMessageNotReadableException::class)
    fun malformed() = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request or missing required header.")
}
