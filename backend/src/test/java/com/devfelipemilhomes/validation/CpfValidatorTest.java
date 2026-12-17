package com.devfelipemilhomes.validation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.assertj.core.api.Assertions.assertThat;

class CpfValidatorTest {
    @ParameterizedTest
    @CsvSource({"00000000191,true", "00000000190,false", "11111111111,false", "123,false", ",true"})
    void validatesSupportedInputs(String value, boolean expected) {
        var validator = new CpfValidator();

        boolean valid = validator.isValid(value, null);

        assertThat(valid).isEqualTo(expected);
    }
}
