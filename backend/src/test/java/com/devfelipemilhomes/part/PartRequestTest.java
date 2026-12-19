package com.devfelipemilhomes.part;

import com.devfelipemilhomes.part.dto.PartRequestDTO;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PartRequestTest {
    @Test
    void acceptsZeroPriceAndRejectsBlankNameNegativeOrExcessivelyPrecisePrice() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new PartRequestDTO("Filtro", null, BigDecimal.ZERO))).isEmpty();
            assertThat(validator.validate(new PartRequestDTO(" ", null, new BigDecimal("-0.01"))))
                    .extracting(v -> v.getPropertyPath().toString()).contains("name", "unitPrice");
            assertThat(validator.validate(new PartRequestDTO("Filtro", null, new BigDecimal("1.001"))))
                    .extracting(v -> v.getPropertyPath().toString()).contains("unitPrice");
        }
    }
}
