package com.loreapp.loreapp.dto.response;

import java.time.LocalDateTime;

/** {@code myHearts} (0, 1 or 2) is the viewer's own; {@code totalHearts} is everybody's added up. */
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
    int myHearts,
    long totalHearts,
    boolean groupPhoto,
    LocalDateTime createdAt
) {}
