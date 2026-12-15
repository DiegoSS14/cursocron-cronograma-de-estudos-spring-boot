package com.cursocron.domain.exception;

import java.util.List;

public class DomainValidationException extends RuntimeException {

    public record FieldErrorDetail(String field, String message) {}

    private final String code;
    private final List<FieldErrorDetail> fieldErrors;

    public DomainValidationException(String message) {
        this("VALIDATION_ERROR", message, List.of());
    }

    public DomainValidationException(String field, String message) {
        this("VALIDATION_ERROR", message, List.of(new FieldErrorDetail(field, message)));
    }

    public DomainValidationException(String code, String message, List<FieldErrorDetail> fieldErrors) {
        super(message);
        this.code = code != null ? code : "VALIDATION_ERROR";
        this.fieldErrors = fieldErrors != null ? List.copyOf(fieldErrors) : List.of();
    }

    public String getCode() {
        return code;
    }

    public List<FieldErrorDetail> getFieldErrors() {
        return fieldErrors;
    }
}

