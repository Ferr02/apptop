package com.loreapp.loreapp.dto.response;

import java.time.LocalDateTime;

public record ChatMessageResponse(
    Long id, String content, Long userId, String username, String userPhotoUrl, LocalDateTime createdAt) {}
