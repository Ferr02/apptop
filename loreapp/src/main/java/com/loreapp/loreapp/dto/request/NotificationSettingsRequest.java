package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotNull;

public record NotificationSettingsRequest(@NotNull Boolean chat, @NotNull Boolean plans, @NotNull Boolean groupPhoto) {}
