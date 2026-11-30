package com.loreapp.loreapp.service;

import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.service.NotificationSettingsService.Kind;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class NotificationSettingsServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 12, 0);

    @Test
    void everythingIsOnByDefaultAndEachKindIsSwitchedOffAlone() {
        User user = new User();
        for (Kind kind : Kind.values()) assertTrue(NotificationSettingsService.wants(user, kind));

        user.setNotifyPlans(false);
        assertFalse(NotificationSettingsService.wants(user, Kind.PLANS));
        assertTrue(NotificationSettingsService.wants(user, Kind.CHAT));
        assertTrue(NotificationSettingsService.wants(user, Kind.GROUP_PHOTO));
    }

    @Test
    void aMuteLastsWhatWasChosen() {
        assertNull(NotificationSettingsService.mutedUntil("OFF", NOW));
        assertEquals(NOW.plusHours(8), NotificationSettingsService.mutedUntil("HOURS_8", NOW));
        assertEquals(NOW.plusDays(7), NotificationSettingsService.mutedUntil("WEEK", NOW));
        assertEquals(NotificationSettingsService.ALWAYS, NotificationSettingsService.mutedUntil("ALWAYS", NOW));
        assertThrows(RuntimeException.class, () -> NotificationSettingsService.mutedUntil("YEAR", NOW));
    }

    @Test
    void aMuteEndsByItself() {
        assertFalse(NotificationSettingsService.isMuted(null, NOW));
        assertTrue(NotificationSettingsService.isMuted(NOW.plusMinutes(1), NOW));
        assertFalse(NotificationSettingsService.isMuted(NOW.minusMinutes(1), NOW));
    }
}
