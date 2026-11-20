package com.loreapp.loreapp.dto.response;

/** The hearts of a photo after the viewer changed theirs, and the event's new total so the screen can update both. */
public record HeartsResponse(int myHearts, long totalHearts, long eventHearts) {}
