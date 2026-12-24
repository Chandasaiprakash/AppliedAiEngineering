package com.example.ai.exception;

import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.client.ResourceAccessException;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({
            CallNotPermittedException.class,
            BulkheadFullException.class,
            ResourceAccessException.class
    })
    public ResponseEntity<?> serviceUnavailable(
            Exception ex) {

        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of(
                        "error", "AI_SERVICE_UNAVAILABLE",
                        "message", "AI service is temporarily unavailable"
                ));
    }

    @ExceptionHandler(RequestNotPermitted.class)
    public ResponseEntity<?> rateLimited(Exception ex) {

        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .body(Map.of(
                        "error", "AI_RATE_LIMIT_EXCEEDED",
                        "message", "Request limit exceeded"
                ));
    }
}