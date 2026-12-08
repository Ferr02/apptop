package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.request.NotificationSettingsRequest;
import com.loreapp.loreapp.dto.response.NotificationSettingsResponse;
import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import com.loreapp.loreapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Which notifications each user wants: by kind, and group by group. Whoever sends a notification passes the possible
 * recipients through {@link #recipients} first.
 */
@Service
public class NotificationSettingsService {

    public enum Kind { CHAT, PLANS, GROUP_PHOTO, ACTIVITY }

    /** "Muted for good": a date nobody will reach. */
    static final LocalDateTime ALWAYS = LocalDateTime.of(9999, 12, 31, 0, 0);

    @Autowired private UserService userService;
    @Autowired private UserRepository userRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;

    /** Of these users, those who want this kind of notification and have not muted the group. */
    public List<User> recipients(Collection<User> users, Kind kind, LoreGroup group) {
        LocalDateTime now = LocalDateTime.now();
        Set<Long> muted = groupMemberRepository.findByGroup(group).stream()
            .filter(member -> isMuted(member.getMutedUntil(), now))
            .map(member -> member.getUser().getId())
            .collect(Collectors.toSet());
        return users.stream().filter(user -> wants(user, kind) && !muted.contains(user.getId())).toList();
    }

    static boolean wants(User user, Kind kind) {
        return switch (kind) {
            case CHAT -> user.isNotifyChat();
            case PLANS -> user.isNotifyPlans();
            case GROUP_PHOTO -> user.isNotifyGroupPhoto();
            case ACTIVITY -> user.isNotifyActivity();
        };
    }

    static boolean isMuted(LocalDateTime mutedUntil, LocalDateTime now) {
        return mutedUntil != null && mutedUntil.isAfter(now);
    }

    /** The end of a mute starting {@code now}; null = not muted. */
    static LocalDateTime mutedUntil(String duration, LocalDateTime now) {
        return switch (duration) {
            case "OFF" -> null;
            case "HOURS_8" -> now.plusHours(8);
            case "WEEK" -> now.plusWeeks(1);
            case "ALWAYS" -> ALWAYS;
            default -> throw new ApiException("notifications.badDuration");
        };
    }

    @Transactional(readOnly = true)
    public NotificationSettingsResponse get(String email) {
        return response(userService.getByEmail(email));
    }

    @Transactional
    public NotificationSettingsResponse update(String email, NotificationSettingsRequest request) {
        User user = userService.getByEmail(email);
        user.setNotifyChat(request.chat());
        user.setNotifyPlans(request.plans());
        user.setNotifyGroupPhoto(request.groupPhoto());
        if (request.activity() != null) user.setNotifyActivity(request.activity());
        userRepository.save(user);
        return response(user);
    }

    @Transactional
    public NotificationSettingsResponse mute(String email, Long groupId, String duration) {
        User user = userService.getByEmail(email);
        GroupMember member = groupMemberRepository.findByUser(user).stream()
            .filter(m -> m.getGroup().getId().equals(groupId)).findFirst()
            .orElseThrow(() -> new ApiException("group.notMember"));
        member.setMutedUntil(mutedUntil(duration, LocalDateTime.now()));
        groupMemberRepository.save(member);
        return response(user);
    }

    private NotificationSettingsResponse response(User user) {
        LocalDateTime now = LocalDateTime.now();
        List<NotificationSettingsResponse.GroupMute> groups = groupMemberRepository.findByUser(user).stream()
            .map(member -> {
                LocalDateTime until = member.getMutedUntil();
                String mute = !isMuted(until, now) ? "OFF" : until.equals(ALWAYS) ? "ALWAYS" : "TEMPORARY";
                long left = "TEMPORARY".equals(mute) ? Duration.between(now, until).toMinutes() : 0;
                return new NotificationSettingsResponse.GroupMute(
                    member.getGroup().getId(), member.getGroup().getName(), mute, left);
            })
            .sorted(Comparator.comparing(NotificationSettingsResponse.GroupMute::name, String.CASE_INSENSITIVE_ORDER))
            .toList();
        return new NotificationSettingsResponse(
            user.isNotifyChat(), user.isNotifyPlans(), user.isNotifyGroupPhoto(), user.isNotifyActivity(), groups);
    }
}
