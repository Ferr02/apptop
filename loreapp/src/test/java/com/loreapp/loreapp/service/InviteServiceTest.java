package com.loreapp.loreapp.service;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class InviteServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 12, 0);

    @Test
    void codesAreEightUnambiguousCharacters() {
        SecureRandom random = new SecureRandom();
        for (int i = 0; i < 200; i++) {
            String code = InviteService.generate(random);
            assertEquals(InviteService.LENGTH, code.length());
            assertTrue(code.chars().allMatch(c -> InviteService.ALPHABET.indexOf(c) >= 0), code);
        }
    }

    @Test
    void whatIsTypedDoesNotNeedCapitalsOrTheHyphen() {
        assertEquals("ABCD2345", InviteService.normalize(" abcd-2345 "));
        assertEquals("ABCD2345", InviteService.normalize("abcd 2345"));
        assertEquals("", InviteService.normalize(null));
        assertEquals("ABCD-2345", InviteService.format("ABCD2345"));
    }

    @Test
    void aCodeWorksOnceAndOnlyForAWhile() {
        assertEquals("ACTIVE", InviteService.status(false, false, NOW.plusDays(1), NOW));
        assertEquals("EXPIRED", InviteService.status(false, false, NOW.minusMinutes(1), NOW));
        assertEquals("USED", InviteService.status(false, true, NOW.plusDays(1), NOW));
        assertEquals("REVOKED", InviteService.status(true, false, NOW.plusDays(1), NOW));
    }

    @Test
    void onlyTheListedEmailsInvite() {
        assertTrue(InviteService.isAdmin("a@example.com, B@example.com", "b@example.com"));
        assertFalse(InviteService.isAdmin("a@example.com", "c@example.com"));
        assertFalse(InviteService.isAdmin("", ""));
        assertFalse(InviteService.isAdmin("", null));
    }
}
