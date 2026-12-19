package com.devfelipemilhomes.validation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.assertj.core.api.Assertions.assertThat;

class PhoneValidatorTest {
    @ParameterizedTest
    @CsvSource({"1122223333,true", "11900000000,true", "11800000000,false", "123,false", "119000000001,false", ",true"})
    void validatesSupportedInputs(String value, boolean expected) {
        var validator = new PhoneValidator();

        boolean valid = validator.isValid(value, null);

        assertThat(valid).isEqualTo(expected);
    }
}
