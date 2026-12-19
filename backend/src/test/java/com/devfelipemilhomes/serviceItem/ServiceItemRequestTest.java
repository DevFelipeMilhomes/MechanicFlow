package com.devfelipemilhomes.serviceItem;

import com.devfelipemilhomes.serviceItem.dto.ServiceItemRequestDTO;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceItemRequestTest {
    @Test
    void acceptsFreeServiceAndRejectsInvalidNameNegativeOrOverprecisionPrice() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new ServiceItemRequestDTO("Inspeção", null, BigDecimal.ZERO))).isEmpty();
            assertThat(validator.validate(new ServiceItemRequestDTO(" ", null, new BigDecimal("-1"))))
                    .extracting(v -> v.getPropertyPath().toString()).contains("name", "basePrice");
            assertThat(validator.validate(new ServiceItemRequestDTO("Inspeção", null, new BigDecimal("10.999"))))
                    .extracting(v -> v.getPropertyPath().toString()).contains("basePrice");
        }
    }
}
