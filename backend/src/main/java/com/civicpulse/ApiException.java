package com.civicpulse;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
    final HttpStatus status;
    final String code;
    public ApiException(HttpStatus status, String code, String message) {
        super(message); this.status=status; this.code=code;
    }
    static ApiException conflict(String message) { return new ApiException(HttpStatus.CONFLICT,"CONFLICT",message); }
    static ApiException forbidden(String message) { return new ApiException(HttpStatus.FORBIDDEN,"FORBIDDEN",message); }
    static ApiException badRequest(String message) { return new ApiException(HttpStatus.BAD_REQUEST,"BAD_REQUEST",message); }
}
