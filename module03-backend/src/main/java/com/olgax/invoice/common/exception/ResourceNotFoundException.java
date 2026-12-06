package com.olgax.invoice.common.exception;

// Use when something is not found in the database (HTTP 404)
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}