package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotNull;

public record SetEventMusicRequest(@NotNull Long trackId) {}
