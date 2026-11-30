package com.loreapp.loreapp.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When the group photo reminder is due is plain date arithmetic: no database or Firebase needed. */
class GroupPhotoReminderServiceTest {

    private static final LocalTime TEN = LocalTime.of(10, 0);

    @Test
    void notBeforeDecember() {
        assertFalse(GroupPhotoReminderService.due(LocalDateTime.of(2026, 11, 30, 23, 59), TEN));
        assertFalse(GroupPhotoReminderService.due(LocalDateTime.of(2026, 7, 15, 12, 0), TEN));
    }

    @Test
    void onTheFirstOfDecemberItWaitsForTheTime() {
        assertFalse(GroupPhotoReminderService.due(LocalDateTime.of(2026, 12, 1, 9, 59), TEN));
        assertTrue(GroupPhotoReminderService.due(LocalDateTime.of(2026, 12, 1, 10, 0), TEN));
    }

    @Test
    void restOfDecemberIsDueAtAnyTime() {
        assertTrue(GroupPhotoReminderService.due(LocalDateTime.of(2026, 12, 2, 0, 0), TEN));   // a server that was off
        assertTrue(GroupPhotoReminderService.due(LocalDateTime.of(2026, 12, 31, 23, 59), TEN));
    }

    @Test
    void onlyOnceAYear() {
        assertFalse(GroupPhotoReminderService.alreadyReminded(null, 2026));
        assertFalse(GroupPhotoReminderService.alreadyReminded(2025, 2026));
        assertTrue(GroupPhotoReminderService.alreadyReminded(2026, 2026));
    }
}
