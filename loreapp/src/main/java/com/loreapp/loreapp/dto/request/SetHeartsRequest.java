package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** How many hearts the viewer gives to a photo: 0 takes them back, 1 or 2 sets them. */
public record SetHeartsRequest(@NotNull @Min(0) @Max(2) Integer hearts) {}
