package com.example.bms.exception;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Standardized error response for all API errors
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy hh:mm:ss")
    private LocalDateTime timestamp;
    
    private int status;
    private String error;
    private String message;
    private String path;
    private String errorCode;
    private List<ApiValidationError> validationErrors;

    /**
     * Creates an ErrorResponse with the given status and message
     */
    public static ErrorResponse of(HttpStatus status, String message) {
        return ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(message)
                .build();
    }

    /**
     * Creates an ErrorResponse with the given status, message and error code
     */
    public static ErrorResponse of(HttpStatus status, String message, String errorCode) {
        return ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(message)
                .errorCode(errorCode)
                .build();
    }

    /**
     * Adds validation errors to the response
     */
    public void addValidationErrors(List<FieldError> fieldErrors) {
        if (validationErrors == null) {
            validationErrors = new ArrayList<>();
        }
        fieldErrors.forEach(this::addValidationError);
    }

    /**
     * Adds a single validation error
     */
    private void addValidationError(FieldError fieldError) {
        if (validationErrors == null) {
            validationErrors = new ArrayList<>();
        }
        validationErrors.add(new ApiValidationError(
                fieldError.getObjectName(),
                fieldError.getField(),
                fieldError.getRejectedValue(),
                fieldError.getDefaultMessage()
        ));
    }

    /**
     * Adds a single object error
     */
    public void addValidationError(ObjectError objectError) {
        if (validationErrors == null) {
            validationErrors = new ArrayList<>();
        }
        validationErrors.add(new ApiValidationError(
                objectError.getObjectName(),
                objectError.getDefaultMessage()
        ));
    }

    /**
     * Inner class for validation error details
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ApiValidationError {
        private String object;
        private String field;
        private Object rejectedValue;
        private String message;

        public ApiValidationError(String object, String message) {
            this.object = object;
            this.message = message;
        }
    }
}
