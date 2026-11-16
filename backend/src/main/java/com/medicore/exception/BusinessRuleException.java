package com.medicore.exception;

/**
 * The request is well-formed but breaks a business rule
 * (booking in the past, outside a doctor's hours, invalid status change...). Mapped to HTTP 400.
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
