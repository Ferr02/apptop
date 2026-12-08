package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotNull;

/** {@code activity} may be missing (apps older than it): it stays as it was. */
public record NotificationSettingsRequest(@NotNull Boolean chat, @NotNull Boolean plans, @NotNull Boolean groupPhoto,
                                          Boolean activity) {}
