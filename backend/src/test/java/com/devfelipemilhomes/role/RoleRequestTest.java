package com.devfelipemilhomes.role;

import com.devfelipemilhomes.role.dto.RoleRequestDTO;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RoleRequestTest {
    @Test
    void allowsOptionalDescriptionAndRejectsInvalidNameOrDescriptionLength() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new RoleRequestDTO("GERENTE", null))).isEmpty();
            assertThat(validator.validate(new RoleRequestDTO(" ", "x")))
                    .extracting(v -> v.getPropertyPath().toString()).contains("name", "description");
        }
    }
}
