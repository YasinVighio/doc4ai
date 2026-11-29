package org.codekraken.doc4ai.web.error;

import org.codekraken.doc4ai.web.dto.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import lombok.extern.slf4j.Slf4j;

/** Turns service exceptions into the JSON error body; never exposes stack traces. */
@Slf4j
@RestControllerAdvice(basePackages = "org.codekraken.doc4ai.web.api")
class ApiExceptionHandler {

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handle(Exception exception) {
        ApiError error = ErrorMapper.map(exception);
        if (HttpStatus.INTERNAL_SERVER_ERROR.value() == error.status()) {
            log.error("Unexpected error in REST call", exception);
        }

        return ResponseEntity.status(error.status()).body(error);
    }
}
