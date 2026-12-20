package com.devfelipemilhomes.stock;

import com.devfelipemilhomes.stock.dto.StockRequestDTO;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StockRequestTest {
    @Test
    void allowsZeroQuantitiesAndRejectsMissingPartNegativeOrOversizedQuantities() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new StockRequestDTO(1L, 0, 0))).isEmpty();
            assertThat(validator.validate(new StockRequestDTO(null, -1, 100_000_000)))
                    .extracting(v -> v.getPropertyPath().toString())
                    .contains("partId", "quantityOnHand", "quantityReserved");
        }
    }
}
