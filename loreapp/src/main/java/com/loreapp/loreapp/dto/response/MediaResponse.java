package com.loreapp.loreapp.dto.response;

import java.time.LocalDateTime;

public record MediaResponse(
    Long id,
    Long eventId,
    String thumbUrl,
    String fullUrl,
    int width,
    int height,
    String uploadedBy,
    boolean canDelete,
    long commentCount,
    LocalDateTime createdAt
) {}
