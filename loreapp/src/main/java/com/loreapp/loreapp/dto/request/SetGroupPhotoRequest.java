package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotNull;

/** Whether a photo is "the group photo" (everybody in the group appears in it). */
public record SetGroupPhotoRequest(@NotNull Boolean groupPhoto) {}
