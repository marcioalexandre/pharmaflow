package com.pharmacyflow.prescription.adapter.inbound.web.advice

import com.pharmacyflow.prescription.application.exception.PrescriptionNotFoundException
import com.pharmacyflow.prescription.domain.exception.InvalidTransitionException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

/** Maps expected workflow failures to user-safe status codes. */
@RestControllerAdvice
class WorkflowExceptionHandler {
    @ExceptionHandler(PrescriptionNotFoundException::class)
    fun notFound() = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Prescription not found.")

    @ExceptionHandler(InvalidTransitionException::class)
    fun conflict() = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "This action is not available for the current status.")

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun badParameter() = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request parameter.")
}
