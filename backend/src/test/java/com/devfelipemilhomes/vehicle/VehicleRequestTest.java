package com.devfelipemilhomes.vehicle;

import com.devfelipemilhomes.vehicle.dto.VehicleRequestDTO;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.assertj.core.api.Assertions.assertThat;

class VehicleRequestTest {
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private final Validator validator = FACTORY.getValidator();

    @AfterAll
    static void closeFactory() {
        FACTORY.close();
    }

    @ParameterizedTest
    @CsvSource({"ABC1234,true", "abc-1D23,true", "12A1234,false", "ABCD12345,false", "ABC123,false"})
    void validatesPlateFormats(String plate, boolean valid) {
        var request = new VehicleRequestDTO(plate, "Marca", "Modelo", "Teste");

        var violations = validator.validateProperty(request, "plate");

        assertThat(violations.isEmpty()).isEqualTo(valid);
    }

    @Test
    void enforcesBrandModelAndProprietorLengthLimits() {
        var atLimit = new VehicleRequestDTO("ABC1234", "a".repeat(60), "m".repeat(100), "p".repeat(150));
        var tooLong = new VehicleRequestDTO("ABC1234", atLimit.brand() + "a", atLimit.model() + "m", atLimit.proprietor() + "p");

        assertThat(validator.validate(atLimit)).isEmpty();
        assertThat(validator.validate(tooLong)).extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("brand", "model", "proprietor");
    }
}
