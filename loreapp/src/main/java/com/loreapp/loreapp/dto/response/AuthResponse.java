package com.loreapp.loreapp.dto.response;

public record AuthResponse(String token, Long userId, String username, String email) {}
