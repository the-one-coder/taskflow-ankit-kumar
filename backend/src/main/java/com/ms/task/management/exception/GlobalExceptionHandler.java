package com.ms.task.management.exception;

import com.ms.task.management.dto.response.ApiErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleResourceNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(404).body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleBadRequest(BadRequestException ex) {
        return ResponseEntity.status(400).body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnauthorized(UnauthorizedException ex) {
        return ResponseEntity.status(401).body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ApiErrorResponse> handleForbidden(ForbiddenException ex) {
        return ResponseEntity.status(403).body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleConflict(ConflictException ex) {
        return ResponseEntity.status(409).body(new ApiErrorResponse(ex.getMessage()));
    }

    /**
     * Handles @Valid failures on @RequestBody parameters.
     * Returns 400 with a structured body.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new HashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            fields.put(fe.getField(), fe.getDefaultMessage());
        }
        return ResponseEntity.status(400).body(new ApiErrorResponse("validation failed", fields));
    }

    /**
     * Handles type conversion failures on path/query parameters.
     * Example: passing a non-UUID string as {projectId} or {taskId}.
     * Returns 400 with a descriptive message instead of 500.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String paramName = ex.getName();
        String requiredType = ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "unknown";
        String message = String.format("invalid value for parameter '%s': expected type %s", paramName, requiredType);
        log.debug("Type mismatch on parameter '{}': {}", paramName, ex.getMessage());
        return ResponseEntity.status(400).body(new ApiErrorResponse(message));
    }

    /**
     * Handles empty path variables — e.g. /projects//tasks where the {projectId}
     * segment is blank. Spring raises MissingPathVariableException in this case.
     * Returns 400 instead of 500.
     */
    @ExceptionHandler(MissingPathVariableException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingPathVariable(MissingPathVariableException ex) {
        String message = String.format("missing required path variable '%s'", ex.getVariableName());
        log.debug("Missing path variable '{}': {}", ex.getVariableName(), ex.getMessage());
        return ResponseEntity.status(400).body(new ApiErrorResponse(message));
    }

    /**
     * Handles malformed or unreadable request body (e.g. invalid JSON).
     * Returns 400 instead of 500.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleMessageNotReadable(HttpMessageNotReadableException ex) {
        log.debug("Unreadable request body: {}", ex.getMessage());
        return ResponseEntity.status(400).body(new ApiErrorResponse("malformed or unreadable request body"));
    }

    /**
     * Handles requests to paths that don't match any route — including double-slash
     * paths like /projects//tasks that Spring 6+ resolves as NoResourceFoundException.
     * Returns 404 with a clear message rather than 500.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoResourceFound(NoResourceFoundException ex) {
        log.debug("No handler found: {}", ex.getMessage());
        return ResponseEntity.status(404).body(
                new ApiErrorResponse("no endpoint found for path: " + ex.getResourcePath()));
    }

    /** Catch-all — logs the unexpected error and returns 500 with message. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(Exception ex) {
        log.error("Unhandled exception", ex);
        return ResponseEntity.status(500).body(new ApiErrorResponse("internal server error"));
    }
}

