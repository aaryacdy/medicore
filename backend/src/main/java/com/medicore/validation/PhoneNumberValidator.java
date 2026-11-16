package com.medicore.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

/** Implements {@link ValidPhoneNumber}. */
public class PhoneNumberValidator implements ConstraintValidator<ValidPhoneNumber, String> {

    private static final Pattern ALLOWED_CHARACTERS = Pattern.compile("^\\+?[0-9 ()\\-]+$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true; // @NotBlank decides whether the field is required
        }
        if (!ALLOWED_CHARACTERS.matcher(value).matches()) {
            return false;
        }
        long digitCount = value.chars().filter(Character::isDigit).count();
        return digitCount >= 7 && digitCount <= 15;
    }
}
