package com.devfelipemilhomes.serviceOrder.dto;

import org.springframework.data.domain.Page;
import java.util.List;

public record ServiceOrderPageDTO(
        List<ServiceOrderResponseDTO> content,
        long totalElements,
        int totalPages,
        int page,
        int size
) {
    public static ServiceOrderPageDTO from(Page<ServiceOrderResponseDTO> result) {
        return new ServiceOrderPageDTO(result.getContent(), result.getTotalElements(),
                result.getTotalPages(), result.getNumber(), result.getSize());
    }
}
