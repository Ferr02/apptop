package com.loreapp.loreapp.dto.response;

/** {@code status}: "ACTIVE", "USED", "EXPIRED" or "REVOKED". {@code code} is written XXXX-XXXX. */
public record InviteResponse(Long id, String code, String status, long daysLeft, String usedBy) {}
