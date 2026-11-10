package com.loreapp.loreapp.dto.response;

import java.time.LocalDateTime;

/** A pending request, as the group's administrators see it (no email). */
public record JoinRequestResponse(Long id, Long userId, String username, String description, String photoUrl,
                                  LocalDateTime createdAt) {}
