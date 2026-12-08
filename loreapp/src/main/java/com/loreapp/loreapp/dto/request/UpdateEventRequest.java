package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

/** What can be changed in an event. {@code participantIds} only counts when the date is today or past. */
public record UpdateEventRequest(
    @NotBlank String title,
    String description,
    @NotNull LocalDate eventDate,
    List<Long> participantIds
) {}
