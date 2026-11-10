package com.loreapp.loreapp.dto.response;

/** What the other members of a group may see about a person (no email). */
public record MemberResponse(Long id, String username, String description, String role, String photoUrl) {}
