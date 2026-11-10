package com.loreapp.loreapp.dto.response;

import java.time.LocalDateTime;

/** authorUsername is null when the viewer is the person who receives the nickname. */
public record NicknameResponse(Long id, String text, String authorUsername, boolean canDelete, LocalDateTime createdAt) {}
