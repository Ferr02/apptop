package com.loreapp.loreapp.service;

import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.EventMediaRepository;
import com.loreapp.loreapp.repository.EventRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import com.loreapp.loreapp.repository.UserRepository;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Tells the rest of the group about new events and new photos. It does not send at once: it waits until the author has
 * been quiet for {@code activity.notification-delay-seconds}, so an event and its photos, or photos uploaded one by one,
 * make a single notification. What is waiting lives in memory: a restart in that minute loses it.
 */
@Service
public class ActivityNotificationService {

    private static final Logger log = LoggerFactory.getLogger(ActivityNotificationService.class);

    /** What one person has done to one event and has not been told yet. */
    private record Key(Long eventId, Long authorId) {}

    private static final class Pending {
        boolean created;
        final Set<Long> photos = new HashSet<>();
        ScheduledFuture<?> timer;
    }

    @Value("${activity.notification-delay-seconds:60}") private long delaySeconds;
    @Value("${activity.notification-ttl-hours:48}") private long ttlHours;

    @Autowired private EventRepository eventRepository;
    @Autowired private EventMediaRepository mediaRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private NotificationSettingsService notificationSettings;
    @Autowired private DisplayNameService displayNames;
    @Autowired private PushService pushService;
    @Autowired private Messages messages;
    @Autowired private PlatformTransactionManager transactions;

    private final Map<Key, Pending> waiting = new HashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    public void eventCreated(Event event, User author) {
        add(event.getId(), author.getId(), true, List.of());
    }

    public void photosAdded(Event event, User author, List<Long> mediaIds) {
        add(event.getId(), author.getId(), false, mediaIds);
    }

    private synchronized void add(Long eventId, Long authorId, boolean created, List<Long> mediaIds) {
        Key key = new Key(eventId, authorId);
        Pending pending = waiting.computeIfAbsent(key, k -> new Pending());
        pending.created |= created;
        pending.photos.addAll(mediaIds);
        if (pending.timer != null) pending.timer.cancel(false);   // the quiet time starts again
        pending.timer = scheduler.schedule(() -> send(key), delaySeconds, TimeUnit.SECONDS);
    }

    private void send(Key key) {
        Pending pending;
        synchronized (this) {
            pending = waiting.remove(key);
        }
        if (pending == null) return;
        try {
            TransactionTemplate transaction = new TransactionTemplate(transactions);
            transaction.executeWithoutResult(status -> notifyGroup(key, pending));
        } catch (RuntimeException e) {
            log.warn("Activity notification failed", e);   // the event and the photos are saved anyway
        }
    }

    /** Reads everything again: in the meantime the event or the photos may have been changed or deleted. */
    private void notifyGroup(Key key, Pending pending) {
        Event event = eventRepository.findById(key.eventId()).orElse(null);
        User author = userRepository.findById(key.authorId()).orElse(null);
        if (event == null || author == null) return;
        int photos = mediaRepository.findAllById(pending.photos).size();
        if (!pending.created && photos == 0) return;

        List<User> others = groupMemberRepository.findByGroup(event.getGroup()).stream()
            .map(GroupMember::getUser)
            .filter(u -> !u.getId().equals(author.getId()))
            .toList();
        String name = DisplayNameService.of(author, displayNames.names(event.getGroup()));
        String code = messageCode(pending.created, event.isFuture(), photos);
        pushService.sendInEachLanguage(
            notificationSettings.recipients(others, NotificationSettingsService.Kind.ACTIVITY, event.getGroup()),
            language -> event.getGroup().getName(),
            language -> messages.get(language, code, name, event.getTitle(),
                code.equals("push.activity.plan")
                    ? event.getEventDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(language))
                    : String.valueOf(photos)),
            "activity", Map.of("type", "event", "eventId", String.valueOf(event.getId())), Duration.ofHours(ttlHours));
    }

    /** Which sentence tells what happened. A new plan has no photos to count: it says its day instead. */
    static String messageCode(boolean created, boolean plan, int photos) {
        if (!created) return photos == 1 ? "push.activity.photo" : "push.activity.photos";
        if (photos == 0) return plan ? "push.activity.plan" : "push.activity.event";
        return photos == 1 ? "push.activity.eventPhoto" : "push.activity.eventPhotos";
    }

    @PreDestroy
    void shutdown() {
        scheduler.shutdownNow();
    }
}
