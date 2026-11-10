package com.loreapp.loreapp.dto.response;

import java.time.LocalDateTime;

public record AdopteeResponse(
    Long id,
    String name,
    String description,
    String photoUrl,
    String photoFullUrl,
    long points,
    String adoptedByUsername,
    LocalDateTime createdAt) {}
