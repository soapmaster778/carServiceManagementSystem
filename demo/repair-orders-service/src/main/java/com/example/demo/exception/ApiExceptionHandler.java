package com.example.demo.exception;
import com.example.demo.repairinfo.RepairInfoNotFoundException;
import com.example.demo.repairinfo.RepairInfoUnavailableException;
import com.example.demo.repairinfo.RepairCatalogCircuitOpenException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.stream.Collectors;

@RestControllerAdvice(basePackages = "com.example.demo.controller")
public class ApiExceptionHandler {
    @ExceptionHandler(IdempotencyConflictException.class)
    ProblemDetail idempotencyConflict(IdempotencyConflictException exception) {
        return problem(HttpStatus.CONFLICT, exception.getMessage());
    }
    @ExceptionHandler(RepairCatalogCircuitOpenException.class)
    ProblemDetail circuitOpen(RepairCatalogCircuitOpenException exception) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }
    @ExceptionHandler(RepairInfoNotFoundException.class)
    ProblemDetail repairInfoNotFound(RepairInfoNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(RepairInfoUnavailableException.class)
    ProblemDetail repairInfoUnavailable(RepairInfoUnavailableException exception) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }
    @ExceptionHandler(WorkshopReadOnlyException.class)
    ProblemDetail maintenance(WorkshopReadOnlyException exception) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }

    @ExceptionHandler(RepairOrderNotFoundException.class)
    ProblemDetail notFound(RepairOrderNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(DuplicateLicensePlateException.class)
    ProblemDetail conflict(DuplicateLicensePlateException exception) {
        return problem(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException exception) {
        String detail = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return problem(HttpStatus.BAD_REQUEST, detail);
    }

    private ProblemDetail problem(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("about:blank"));
        return problem;
    }
}
