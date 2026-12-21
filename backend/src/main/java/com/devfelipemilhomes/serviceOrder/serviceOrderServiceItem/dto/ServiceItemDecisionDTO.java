package com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem.dto;

import com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem.AuthorizationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;

public record ServiceItemDecisionDTO(
        @NotNull AuthorizationStatus decision,
        @NotBlank @Size(max = 255) String clientDecisionReference
) {
    @AssertTrue(message = "Decision must be AUTHORIZED or REJECTED")
    public boolean isValidDecision() {
        return decision == AuthorizationStatus.AUTHORIZED || decision == AuthorizationStatus.REJECTED;
    }
}
