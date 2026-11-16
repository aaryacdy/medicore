package com.medicore.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Parameterised tests: one test method, many inputs. */
class PhoneNumberValidatorTest {

    private final PhoneNumberValidator validator = new PhoneNumberValidator();

    @ParameterizedTest(name = "\"{0}\" is valid")
    @ValueSource(strings = {"07700 900123", "+44 20 7946 0101", "(020) 7946-0101", "02079460101"})
    void acceptsRealisticNumbers(String phone) {
        assertThat(validator.isValid(phone, null)).isTrue();
    }

    @ParameterizedTest(name = "\"{0}\" is rejected")
    @ValueSource(strings = {"call me", "12345", "+44 20 7946 0101 0101 01", "0770O900123", "07700#900123"})
    void rejectsInvalidNumbers(String phone) {
        assertThat(validator.isValid(phone, null)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void leavesRequiredCheckToNotBlank(String phone) {
        assertThat(validator.isValid(phone, null)).isTrue();
    }
}
