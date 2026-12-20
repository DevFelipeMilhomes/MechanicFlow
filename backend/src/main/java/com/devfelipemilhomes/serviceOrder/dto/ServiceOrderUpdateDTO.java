package com.devfelipemilhomes.serviceOrder.dto;

import com.devfelipemilhomes.serviceOrder.ServiceOrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.util.StringUtils;

@Schema(name = "Ordem de serviço para atualizar")
public record ServiceOrderUpdateDTO(
        @NotNull(message = "Required field")
        @Schema(name = "status", example = "OPEN")
        ServiceOrderStatus status,
        @Schema(name = "motivo_do_cancelamento", example = "falta de produto",
                description = "Obrigatório para CANCELLED; deve ser omitido nos demais estados")
        String cancellationReason
) {
    @AssertTrue(message = "Cancellation reason is required only when cancelling an order")
    @JsonIgnore
    public boolean isCancellationReasonValid() {
        return status == ServiceOrderStatus.CANCELLED
                ? StringUtils.hasText(cancellationReason)
                : cancellationReason == null;
    }
}
