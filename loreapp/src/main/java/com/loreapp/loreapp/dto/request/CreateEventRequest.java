package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public record CreateEventRequest(
    @NotBlank String title,
    String description,
    @NotNull LocalDate eventDate,
    List<Long> participantIds,
    List<Long> adopteeIds
) {}
