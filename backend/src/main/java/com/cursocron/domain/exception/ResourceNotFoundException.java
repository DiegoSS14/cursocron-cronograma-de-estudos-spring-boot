package com.cursocron.domain.exception;

public class ResourceNotFoundException extends RuntimeException {

    private final String code;

    public ResourceNotFoundException(String message) {
        this("RESOURCE_NOT_FOUND", message);
    }

    public ResourceNotFoundException(String code, String message) {
        super(message);
        this.code = code != null ? code : "RESOURCE_NOT_FOUND";
    }

    public String getCode() {
        return code;
    }
}

