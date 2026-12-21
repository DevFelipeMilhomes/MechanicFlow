package com.devfelipemilhomes.privacy;

import java.time.OffsetDateTime;

public record PrivacyRequestResponse(
        Long id, String subjectType, Long subjectId, String requestType, String status,
        String details, String decisionReason, OffsetDateTime requestedAt,
        OffsetDateTime decidedAt, Long decidedBy
) {}
