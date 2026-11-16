package com.medicore.exception;

/** The request clashes with existing data (duplicate email, double booking...). Mapped to HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
