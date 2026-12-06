package com.olgax.invoice.common.exception;

// Use when the user sends wrong data (HTTP 400)
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}