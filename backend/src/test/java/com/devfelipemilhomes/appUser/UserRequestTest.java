package com.devfelipemilhomes.appUser;

import com.devfelipemilhomes.appUser.dto.UserRequestDTO;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserRequestTest {
    @Test
    void acceptsCompleteUserAndRejectsInvalidCredentialsIdentityAndEmail() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new UserRequestDTO("alice", "secret123", 1L, "alice@example.invalid"))).isEmpty();
            assertThat(validator.validate(new UserRequestDTO("ab", "short", null, "invalid")))
                    .extracting(v -> v.getPropertyPath().toString())
                    .contains("username", "password", "ProfessionalId", "email");
        }
    }
}
