package com.example.studymate2.Data;

public class ApiException extends Exception {
    private final int statusCode;

    public ApiException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public boolean isUnauthorized() {
        return statusCode == 401;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
