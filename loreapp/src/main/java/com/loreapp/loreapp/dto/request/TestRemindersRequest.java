package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotBlank;

/** {@code stage}: "first", "second" or "both". */
public record TestRemindersRequest(@NotBlank String stage) {}
