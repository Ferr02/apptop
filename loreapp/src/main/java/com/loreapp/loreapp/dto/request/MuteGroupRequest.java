package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotBlank;

/** {@code duration}: "OFF" (not muted), "HOURS_8", "WEEK" or "ALWAYS". */
public record MuteGroupRequest(@NotBlank String duration) {}
