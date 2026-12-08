package com.loreapp.loreapp.service;

import org.junit.jupiter.api.Test;

import static com.loreapp.loreapp.service.ActivityNotificationService.messageCode;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ActivityNotificationServiceTest {

    @Test
    void photosAddedToAnExistingEvent() {
        assertEquals("push.activity.photo", messageCode(false, false, 1));
        assertEquals("push.activity.photos", messageCode(false, false, 4));
    }

    @Test
    void aNewEventIsToldTogetherWithItsPhotos() {
        assertEquals("push.activity.event", messageCode(true, false, 0));
        assertEquals("push.activity.plan", messageCode(true, true, 0));
        assertEquals("push.activity.eventPhoto", messageCode(true, false, 1));
        assertEquals("push.activity.eventPhotos", messageCode(true, false, 3));
    }
}
