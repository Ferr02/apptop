package com.loreapp.loreapp.dto.response;

import java.time.LocalDateTime;

public record GroupResponse(Long id, String name, String description, String createdByUsername,
                            LocalDateTime createdAt, String photoUrl, String photoFullUrl) {}
