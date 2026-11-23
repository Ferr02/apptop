package com.loreapp.loreapp.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The decisions of the reminders are plain date arithmetic: no database or Firebase needed. */
class PlanReminderServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 23);

    @Test
    void anEventCreatedBeforeItsDayWasAPlan() {
        assertTrue(PlanReminderService.wasPlan(LocalDateTime.of(2026, 11, 22, 23, 59), DAY));
        assertTrue(PlanReminderService.wasPlan(LocalDateTime.of(2026, 10, 1, 9, 0), DAY));
    }

    @Test
    void anEventCreatedOnItsDayOrAfterWasNotAPlan() {
        assertFalse(PlanReminderService.wasPlan(LocalDateTime.of(2026, 11, 23, 0, 1), DAY));
        assertFalse(PlanReminderService.wasPlan(LocalDateTime.of(2026, 11, 25, 12, 0), DAY));
        assertFalse(PlanReminderService.wasPlan(null, DAY));
    }

    @Test
    void theFirstReminderWaitsForTheTimeOfTheDay() {
        LocalTime nine = LocalTime.of(9, 0);
        assertFalse(PlanReminderService.firstDue(DAY, LocalDateTime.of(2026, 11, 23, 8, 59), nine));
        assertTrue(PlanReminderService.firstDue(DAY, LocalDateTime.of(2026, 11, 23, 9, 0), nine));
        assertTrue(PlanReminderService.firstDue(DAY, LocalDateTime.of(2026, 11, 23, 18, 30), nine));   // a server that was off
    }

    @Test
    void atMidnightTheFirstReminderIsDueAsTheDayStarts() {
        assertTrue(PlanReminderService.firstDue(DAY, LocalDateTime.of(2026, 11, 23, 0, 0), LocalTime.MIDNIGHT));
        assertFalse(PlanReminderService.firstDue(DAY, LocalDateTime.of(2026, 11, 22, 23, 59), LocalTime.MIDNIGHT));
    }

    @Test
    void theSecondReminderComesTheConfiguredMinutesAfterTheFirst() {
        LocalDateTime first = LocalDateTime.of(2026, 11, 23, 0, 0, 30);
        assertFalse(PlanReminderService.secondDue(first, first.plusMinutes(9), 10));
        assertTrue(PlanReminderService.secondDue(first, first.plusMinutes(10), 10));
        assertFalse(PlanReminderService.secondDue(null, first.plusMinutes(60), 10));
    }
}
