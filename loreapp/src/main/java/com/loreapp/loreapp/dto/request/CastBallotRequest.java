package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotNull;

public record CastBallotRequest(@NotNull Boolean inFavor) {}
