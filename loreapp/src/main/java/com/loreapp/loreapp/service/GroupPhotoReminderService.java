package com.loreapp.loreapp.service;

import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.EventMediaRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import com.loreapp.loreapp.repository.GroupRepository;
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
import java.time.Month;
import java.util.List;
import java.util.Map;

/**
 * In December, a push notification to every member of a group that has no photo marked as "the group photo" (everybody
 * appears) in the year yet, so there is still time to take one before the Wrapped. It goes out once per group and year:
 * the year is kept on the group, so a server that was off on 1 December sends it as soon as it is back (still in December).
 */
@Service
public class GroupPhotoReminderService {

    private static final Logger log = LoggerFactory.getLogger(GroupPhotoReminderService.class);

    @Value("${group-photo.reminder-time:10:00}") private LocalTime reminderTime;
    /** Firebase drops the notification after this long if the phone cannot be reached. */
    @Value("${group-photo.reminder-ttl-hours:48}") private long ttlHours;

    @Autowired private GroupRepository groupRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private EventMediaRepository mediaRepository;
    @Autowired private PushService pushService;
    @Autowired private Messages messages;
    @Autowired private NotificationSettingsService notificationSettings;

    /** Every ten minutes. Transactional: the members are loaded lazily. */
    @Scheduled(initialDelay = 40_000, fixedDelay = 600_000)
    @Transactional
    public void run() {
        try {
            sendDueReminders(LocalDateTime.now());
        } catch (RuntimeException e) {
            log.warn("Group photo reminders failed: {}", e.getMessage());
        }
    }

    void sendDueReminders(LocalDateTime now) {
        if (!due(now, reminderTime)) return;
        int year = now.getYear();
        for (LoreGroup group : groupRepository.findAll()) {
            if (alreadyReminded(group.getGroupPhotoReminderYear(), year)) continue;
            // Everything up to the end of the year counts, plans of December included.
            boolean hasOne = !mediaRepository.groupPhotos(group, LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 1, 1)).isEmpty();
            if (hasOne) continue;
            List<User> members = groupMemberRepository.findByGroup(group).stream().map(GroupMember::getUser).toList();
            group.setGroupPhotoReminderYear(year);
            groupRepository.save(group);
            pushService.sendInEachLanguage(notificationSettings.recipients(members, NotificationSettingsService.Kind.GROUP_PHOTO, group),
                language -> group.getName(), language -> messages.get(language, "push.groupPhoto"),
                "plans", Map.of("type", "group", "groupId", String.valueOf(group.getId())), Duration.ofHours(ttlHours));
            log.info("Group photo reminder for '{}': {} members", group.getName(), members.size());
        }
    }

    /** From the reminder time on 1 December, and for the rest of December. */
    static boolean due(LocalDateTime now, LocalTime at) {
        if (now.getMonth() != Month.DECEMBER) return false;
        return now.getDayOfMonth() > 1 || !now.toLocalTime().isBefore(at);
    }

    static boolean alreadyReminded(Integer reminderYear, int year) {
        return reminderYear != null && reminderYear == year;
    }
}
