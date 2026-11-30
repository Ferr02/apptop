package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.TestRemindersResponse;
import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.EventMediaRepository;
import com.loreapp.loreapp.repository.EventRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * The reminders of a plan (an event that was created before its day) once its day arrives, sent as push notifications
 * to the members who marked themselves as going:
 * <ol>
 *   <li>the <b>first</b> one, when the day starts ({@code plan.reminder-time}, 00:00 by default): "today is this event,
 *       upload your photos";</li>
 *   <li>the <b>second</b> one, {@code plan.second-reminder-delay-minutes} after the first (10 minutes for testing, a day or
 *       so in production), only to those who still have not uploaded any photo of the event.</li>
 * </ol>
 * It runs every half a minute. What was already sent is kept on the event, so nothing is sent twice, and a server that
 * was off at midnight sends the first one as soon as it is back (the same day).
 */
@Service
public class PlanReminderService {

    private static final Logger log = LoggerFactory.getLogger(PlanReminderService.class);

    @Value("${plan.reminder-time:00:00}") private LocalTime reminderTime;
    @Value("${plan.second-reminder-delay-minutes:10}") private long secondDelayMinutes;
    /** How long Firebase keeps trying to deliver each reminder; after that it is dropped (a late "today is the day" is wrong). */
    @Value("${plan.first-reminder-ttl-hours:6}") private long firstTtlHours;
    @Value("${plan.second-reminder-ttl-hours:6}") private long secondTtlHours;
    /** Development only: lets a group administrator send the two reminders at once, to try them. Off by default. */
    @Value("${plan.test-endpoints:false}") private boolean testEndpoints;

    @Autowired private EventRepository eventRepository;
    @Autowired private EventMediaRepository mediaRepository;
    @Autowired private PushService pushService;
    @Autowired private Messages messages;
    @Autowired private NotificationSettingsService notificationSettings;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserService userService;

    /** Every half a minute. Transactional: the participants of an event are loaded lazily. */
    @Scheduled(initialDelay = 20_000, fixedDelay = 30_000)
    @Transactional
    public void run() {
        try {
            sendDueReminders(LocalDateTime.now());
        } catch (RuntimeException e) {
            log.warn("Plan reminders failed: {}", e.getMessage());
        }
    }

    void sendDueReminders(LocalDateTime now) {
        LocalDate today = now.toLocalDate();

        for (Event event : eventRepository.findByEventDateAndFirstReminderAtIsNull(today)) {
            if (!wasPlan(event.getCreatedAt(), event.getEventDate())) continue;   // created for today: nobody planned it
            if (!firstDue(event.getEventDate(), now, reminderTime)) continue;
            event.setFirstReminderAt(now);
            eventRepository.save(event);
            log.info("Plan reminder 1 for '{}': {} going", event.getTitle(), sendFirst(event));
        }

        // The day before counts too: a first reminder at 23:55 would otherwise lose its second one.
        for (Event event : eventRepository
                .findByEventDateGreaterThanEqualAndFirstReminderAtIsNotNullAndSecondReminderAtIsNull(today.minusDays(1))) {
            if (!secondDue(event.getFirstReminderAt(), now, secondDelayMinutes)) continue;
            event.setSecondReminderAt(now);
            eventRepository.save(event);
            log.info("Plan reminder 2 for '{}': {} without photos", event.getTitle(), sendSecond(event));
        }
    }

    /** Notifies the first reminder to the participants; returns how many. */
    private int sendFirst(Event event) {
        List<User> going = List.copyOf(event.getParticipants());
        pushService.sendInEachLanguage(notificationSettings.recipients(going, NotificationSettingsService.Kind.PLANS, event.getGroup()),
            language -> event.getTitle(), language -> messages.get(language, "push.plan.first"), "plans", data(event),
            Duration.ofHours(firstTtlHours));
        return going.size();
    }

    /** Notifies the second reminder to the participants without photos of the event; returns how many. */
    private int sendSecond(Event event) {
        List<User> withoutPhotos = event.getParticipants().stream()
            .filter(user -> !mediaRepository.existsByEventAndUploadedBy(event, user)).toList();
        pushService.sendInEachLanguage(notificationSettings.recipients(withoutPhotos, NotificationSettingsService.Kind.PLANS, event.getGroup()),
            language -> messages.get(language, "push.plan.second.title", event.getTitle()),
            language -> messages.get(language, "push.plan.second"), "plans", data(event), Duration.ofHours(secondTtlHours));
        return withoutPhotos.size();
    }

    // ---------- Tools to try the reminders (development) ----------

    /** The viewer may use the test tools on this event: they are switched on and the viewer administers its group. */
    public boolean canTest(Event event, User viewer) {
        return testEndpoints && isAdmin(event, viewer);
    }

    private boolean isAdmin(Event event, User user) {
        return groupMemberRepository.findByGroupAndUser(event.getGroup(), user)
            .map(m -> "ADMIN".equals(m.getRole())).orElse(false);
    }

    /**
     * Sends the reminders of an event right now, whatever its date, with the same text and the same rule as the real ones.
     * It does not mark them as sent, so it can be repeated. {@code stage}: "first", "second" or "both".
     */
    @Transactional
    public TestRemindersResponse test(String email, Long eventId, String stage) {
        if (!testEndpoints) throw new ApiException("reminders.testsOff");
        User user = userService.getByEmail(email);
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new ApiException("event.notFound"));
        if (!isAdmin(event, user)) throw new ApiException("reminders.adminOnly");
        boolean first = "first".equals(stage) || "both".equals(stage);
        boolean second = "second".equals(stage) || "both".equals(stage);
        if (!first && !second) throw new ApiException("reminders.badStage");
        log.info("Test of the plan reminders for '{}' ({}), asked by an administrator", event.getTitle(), stage);
        return new TestRemindersResponse(first ? sendFirst(event) : -1, second ? sendSecond(event) : -1);
    }

    private static Map<String, String> data(Event event) {
        return Map.of("type", "event", "eventId", String.valueOf(event.getId()));
    }

    /** It was a plan: the event was created before its own day. */
    static boolean wasPlan(LocalDateTime createdAt, LocalDate eventDate) {
        return createdAt != null && eventDate != null && createdAt.toLocalDate().isBefore(eventDate);
    }

    /** The first reminder is due from {@code at} on the day of the event. */
    static boolean firstDue(LocalDate eventDate, LocalDateTime now, LocalTime at) {
        return !now.isBefore(eventDate.atTime(at));
    }

    /** The second reminder is due {@code delayMinutes} after the first one. */
    static boolean secondDue(LocalDateTime firstAt, LocalDateTime now, long delayMinutes) {
        return firstAt != null && !now.isBefore(firstAt.plusMinutes(delayMinutes));
    }
}
