package com.loreapp.loreapp.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeviceTokenRequest(@NotBlank @Size(max = 500) String token) {}
