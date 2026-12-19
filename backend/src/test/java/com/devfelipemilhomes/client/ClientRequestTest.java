package com.devfelipemilhomes.client;

import com.devfelipemilhomes.client.dto.ClientRequestDTO;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClientRequestTest {
    @Test
    void emailIsOptionalAndFormattedCpfExceedsDtoLength() {
        var valid = new ClientRequestDTO("Cliente teste", "00000000191", "11900000000", null);
        var invalid = new ClientRequestDTO("A", "000.000.001-91", "123", "email");
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();

            assertThat(validator.validate(valid)).isEmpty();
            assertThat(validator.validate(invalid)).extracting(v -> v.getPropertyPath().toString())
                    .contains("name", "cpf", "phone", "email");
        }
    }
}
