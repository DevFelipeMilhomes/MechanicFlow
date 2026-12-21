package com.devfelipemilhomes.privacy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PrivacyRequestDTO(
        @NotNull SubjectType subjectType,
        @NotNull @Positive Long subjectId,
        @NotNull RequestType requestType,
        @NotBlank @Size(max = 1000) String details
) {
    public enum SubjectType { CLIENT, VEHICLE, PROFESSIONAL }
    public enum RequestType { ACCESS, CORRECTION, ERASURE }
}
