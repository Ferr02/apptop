package com.loreapp.loreapp.dto.response;

/** How many people each test reminder was sent to ({@code -1} for the one that was not asked for). */
public record TestRemindersResponse(int firstSentTo, int secondSentTo) {}
