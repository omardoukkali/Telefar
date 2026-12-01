package com.chatdesktop.server.service;

public class ValidationException extends RuntimeException {
    public ValidationException(String message) {
        super(message);
    }
}