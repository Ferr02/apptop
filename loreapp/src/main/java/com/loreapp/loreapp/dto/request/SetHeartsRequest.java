package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** The level of the viewer's heart on a photo: 1 to 5, or 0 to take it off. */
public record SetHeartsRequest(@NotNull @Min(0) @Max(5) Integer hearts) {}
