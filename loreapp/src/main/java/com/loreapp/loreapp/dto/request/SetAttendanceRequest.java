package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotNull;

/** {@code going}: true to mark yourself as a participant of the event, false to unmark yourself. */
public record SetAttendanceRequest(@NotNull Boolean going) {}
