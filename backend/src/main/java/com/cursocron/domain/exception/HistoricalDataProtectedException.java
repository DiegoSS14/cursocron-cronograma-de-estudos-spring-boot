package com.cursocron.domain.exception;

public class HistoricalDataProtectedException extends RuntimeException {

    private final String code;

    public HistoricalDataProtectedException(String message) {
        this("HISTORICAL_DATA_PROTECTED", message);
    }

    public HistoricalDataProtectedException(String code, String message) {
        super(message);
        this.code = code != null ? code : "HISTORICAL_DATA_PROTECTED";
    }

    public String getCode() {
        return code;
    }
}

