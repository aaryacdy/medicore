package com.medicore.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Custom Bean Validation constraint for phone numbers.
 * Accepts UK and international formats such as "07700 900123", "+44 20 7946 0101", "(020) 7946-0101".
 * Null values are valid – combine with {@code @NotBlank} when the field is mandatory.
 */
@Documented
@Constraint(validatedBy = PhoneNumberValidator.class)
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPhoneNumber {

    String message() default "must be a valid phone number (digits, spaces, +, - or brackets; 7–15 digits)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
