package com.loreapp.loreapp.dto.response;

/** How many chat messages of a group the viewer has not read yet (only groups with at least one are listed). */
public record ChatUnreadResponse(Long groupId, long count) {}
