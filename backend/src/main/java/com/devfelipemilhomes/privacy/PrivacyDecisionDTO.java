package com.devfelipemilhomes.privacy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PrivacyDecisionDTO(
        @NotNull Decision decision,
        @NotBlank @Size(max = 1000) String reason
) {
    public enum Decision { APPROVED, DENIED }
}
