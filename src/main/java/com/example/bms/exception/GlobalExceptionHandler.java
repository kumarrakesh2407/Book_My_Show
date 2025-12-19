package com.example.bms.exception;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Objects;

/**
 * Global exception handler for the application.
 * Handles exceptions and returns appropriate error responses.
 */
@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Handle ResourceNotFoundException. Triggered when a requested resource is not found.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    protected ResponseEntity<Object> handleResourceNotFound(ResourceNotFoundException ex, WebRequest request) {
        log.error("Resource not found: {}", ex.getMessage());
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.NOT_FOUND,
            ex.getMessage(),
            "RESOURCE_NOT_FOUND"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        return buildResponseEntity(errorResponse);
    }

    /**
     * Handle SeatUnavailableException. Triggered when a seat is not available for booking.
     */
    @ExceptionHandler(SeatUnavailableException.class)
    protected ResponseEntity<Object> handleSeatUnavailable(SeatUnavailableException ex, WebRequest request) {
        log.error("Seat unavailable: {}", ex.getMessage());
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.CONFLICT,
            ex.getMessage(),
            "SEAT_UNAVAILABLE"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        return buildResponseEntity(errorResponse);
    }

    /**
     * Handle MethodArgumentNotValidException. Triggered when an object fails @Valid validation.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        log.error("Validation error: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.BAD_REQUEST,
            "Validation error. Check 'errors' field for details.",
            "VALIDATION_ERROR"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        // Add validation errors
        errorResponse.addValidationErrors(ex.getBindingResult().getFieldErrors());
        errorResponse.addValidationError(ex.getBindingResult().getGlobalError());
        
        return buildResponseEntity(errorResponse);
    }

    /**
     * Handle ConstraintViolationException. Triggered when @Validated fails.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    protected ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
        log.error("Constraint violation: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.BAD_REQUEST,
            "Constraint violation: " + ex.getMessage(),
            "CONSTRAINT_VIOLATION"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    /**
     * Handle DataIntegrityViolationException. Triggered when there's a database constraint violation.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    protected ResponseEntity<Object> handleDataIntegrityViolation(DataIntegrityViolationException ex, WebRequest request) {
        log.error("Data integrity violation: {}", ex.getMessage());
        
        String message = "Data integrity violation";
        if (ex.getCause() != null && ex.getCause().getMessage() != null) {
            message = ex.getCause().getMessage();
        }
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.CONFLICT,
            message,
            "DATA_INTEGRITY_VIOLATION"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    /**
     * Handle MethodArgumentTypeMismatchException. Triggered when a method argument is not the expected type.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    protected ResponseEntity<Object> handleMethodArgumentTypeMismatch(
            MethodArgumentTypeMismatchException ex, WebRequest request) {
        log.error("Method argument type mismatch: {}", ex.getMessage());
        
        String message = String.format(
            "The parameter '%s' of value '%s' could not be converted to type '%s'",
            ex.getName(),
            ex.getValue(),
            Objects.requireNonNull(ex.getRequiredType()).getSimpleName()
        );
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.BAD_REQUEST,
            message,
            "INVALID_PARAMETER_TYPE"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    /**
     * Handle IllegalArgumentException. Triggered when an illegal or inappropriate argument is passed.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    protected ResponseEntity<Object> handleIllegalArgument(IllegalArgumentException ex, WebRequest request) {
        log.error("Illegal argument: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.BAD_REQUEST,
            ex.getMessage(),
            "INVALID_ARGUMENT"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    /**
     * Handle IllegalStateException. Triggered when a method has been invoked at an illegal or inappropriate time.
     */
    @ExceptionHandler(IllegalStateException.class)
    protected ResponseEntity<Object> handleIllegalState(IllegalStateException ex, WebRequest request) {
        log.error("Illegal state: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.CONFLICT,
            ex.getMessage(),
            "ILLEGAL_STATE"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    /**
     * Handle all other unhandled exceptions.
     */
    @ExceptionHandler(Exception.class)
    protected ResponseEntity<Object> handleAllUncaughtException(Exception ex, WebRequest request) {
        log.error("Unhandled error: {}", ex.getMessage(), ex);
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "An unexpected error occurred",
            "INTERNAL_SERVER_ERROR"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    // Override other exception handlers from ResponseEntityExceptionHandler
    
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.error("Message not readable: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.BAD_REQUEST,
            "Malformed JSON request",
            "MALFORMED_JSON"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpHeaders headers, 
            HttpStatusCode status, WebRequest request) {
        log.error("Method not allowed: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.METHOD_NOT_ALLOWED,
            String.format("Method '%s' is not supported for this endpoint", ex.getMethod()),
            "METHOD_NOT_ALLOWED"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpHeaders headers, 
            HttpStatusCode status, WebRequest request) {
        log.error("Media type not supported: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            "Unsupported media type: " + ex.getContentType(),
            "UNSUPPORTED_MEDIA_TYPE"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    @Override
    protected ResponseEntity<Object> handleNoHandlerFoundException(
            NoHandlerFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.error("No handler found: {} {}", ex.getHttpMethod(), ex.getRequestURL());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.NOT_FOUND,
            String.format("No handler found for %s %s", ex.getHttpMethod(), ex.getRequestURL()),
            "ENDPOINT_NOT_FOUND"
        );
        errorResponse.setPath(ex.getRequestURL());
        
        return buildResponseEntity(errorResponse);
    }

    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException ex, HttpHeaders headers, 
            HttpStatusCode status, WebRequest request) {
        log.error("Missing request parameter: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.BAD_REQUEST,
            String.format("Required parameter '%s' is not present", ex.getParameterName()),
            "MISSING_PARAMETER"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(
            MissingServletRequestPartException ex, HttpHeaders headers, 
            HttpStatusCode status, WebRequest request) {
        log.error("Missing request part: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.BAD_REQUEST,
            String.format("Required part '%s' is not present", ex.getRequestPartName()),
            "MISSING_PART"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        return buildResponseEntity(errorResponse);
    }

    protected ResponseEntity<Object> handleBindException(
            BindException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.error("Binding error: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.of(
            HttpStatus.BAD_REQUEST,
            "Binding error. Check 'errors' field for details.",
            "BINDING_ERROR"
        );
        errorResponse.setPath(((ServletWebRequest) request).getRequest().getRequestURI());
        
        // Add binding errors
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errorResponse.addValidationError(fieldError);
        }
        
        return buildResponseEntity(errorResponse);
    }

    /**
     * Helper method to build the response entity with the error response.
     */
    private ResponseEntity<Object> buildResponseEntity(ErrorResponse errorResponse) {
        return new ResponseEntity<>(errorResponse, HttpStatus.valueOf(errorResponse.getStatus()));
    }
}
