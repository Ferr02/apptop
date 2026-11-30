package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.ChatMessageResponse;
import com.loreapp.loreapp.dto.response.ChatUnreadResponse;
import com.loreapp.loreapp.entity.ChatMessage;
import com.loreapp.loreapp.entity.ChatRead;
import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.ChatMessageRepository;
import com.loreapp.loreapp.repository.ChatReadRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
public class ChatService {

    public static final int MAX_LENGTH = 1000;

    @Autowired private ChatMessageRepository messageRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private MediaStorage storage;
    @Autowired private DisplayNameService displayNames;
    @Autowired private ChatReadRepository readRepository;
    @Autowired private PushService pushService;
    @Autowired private NotificationSettingsService notificationSettings;
    @Autowired private AdopteeService adopteeService;
    /** Hidden for now: see docs/features/adoptees.md. The app has its own switch, features.ts. */
    @Value("${features.adoptees:false}") private boolean adopteesEnabled;

    /**
     * Oldest first. With no parameter: the latest messages. With {@code after}: what is newer than that id (to
     * poll for news). With {@code before}: the page of messages just older than that id (to scroll back).
     */
    public List<ChatMessageResponse> list(String email, Long groupId, Long after, Long before) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        User reader = requireMember(email, group);

        List<ChatMessage> messages;
        if (after != null) {
            messages = messageRepository.findTop200ByGroupAndIdGreaterThanOrderByIdAsc(group, after);
        } else {
            messages = new ArrayList<>(before != null
                ? messageRepository.findTop50ByGroupAndIdLessThanOrderByIdDesc(group, before)
                : messageRepository.findTop50ByGroupOrderByIdDesc(group));
            Collections.reverse(messages);
        }
        // Showing the latest messages (or the news while the chat is open) counts as having read them.
        // Scrolling back to older messages (before) changes nothing.
        if (before == null && !messages.isEmpty()) {
            markRead(group, reader, messages.get(messages.size() - 1).getId());
        }
        Map<Long, String> names = displayNames.names(group);
        return messages.stream().map(m -> toResponse(m, names)).toList();
    }

    /**
     * Unread messages (written by other people) in every group the viewer belongs to; only groups with some.
     * The first time a group is asked about, everything already in it counts as read: the old history does not
     * show up as a pile of "new" messages.
     */
    @Transactional
    public List<ChatUnreadResponse> unread(String email) {
        User me = userService.getByEmail(email);
        List<ChatUnreadResponse> result = new ArrayList<>();
        for (GroupMember membership : groupMemberRepository.findByUser(me)) {
            LoreGroup group = membership.getGroup();
            ChatRead read = readRepository.findByGroupAndUser(group, me).orElse(null);
            if (read == null) {
                long latest = messageRepository.findFirstByGroupOrderByIdDesc(group).map(ChatMessage::getId).orElse(0L);
                markRead(group, me, latest);
                continue;
            }
            long count = messageRepository.countByGroupAndIdGreaterThanAndUserNot(group, read.getLastReadId(), me);
            if (count > 0) result.add(new ChatUnreadResponse(group.getId(), count));
        }
        return result;
    }

    /** Moves the "read up to here" mark forward (never backwards). */
    private void markRead(LoreGroup group, User user, long upToId) {
        ChatRead read = readRepository.findByGroupAndUser(group, user).orElseGet(() -> {
            ChatRead created = new ChatRead();
            created.setGroup(group);
            created.setUser(user);
            return created;
        });
        if (read.getId() == null || upToId > read.getLastReadId()) {
            read.setLastReadId(Math.max(upToId, read.getLastReadId()));
            readRepository.save(read);
        }
    }

    public ChatMessageResponse send(String email, Long groupId, String rawContent) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        User user = requireMember(email, group);

        String content = rawContent == null ? "" : rawContent.strip();
        if (content.isEmpty()) throw new ApiException("chat.empty");
        if (content.length() > MAX_LENGTH) {
            throw new ApiException("chat.tooLong", MAX_LENGTH);
        }

        ChatMessage message = new ChatMessage();
        message.setGroup(group);
        message.setUser(user);
        message.setContent(content);
        ChatMessage saved = messageRepository.save(message);
        Map<Long, String> names = displayNames.names(group);
        notifyOthers(group, user, saved, names);
        return toResponse(saved, names);
    }

    /** Push notification to the other members of the group. It must never make sending the message fail. */
    private void notifyOthers(LoreGroup group, User sender, ChatMessage message, Map<Long, String> names) {
        try {
            List<User> others = groupMemberRepository.findByGroup(group).stream()
                .map(GroupMember::getUser)
                .filter(u -> !u.getId().equals(sender.getId()))
                .toList();
            String text = message.getContent();
            String preview = text.length() > 120 ? text.substring(0, 117) + "..." : text;
            // With adoptees on, the notification "speaks" as the group's leading one; otherwise it shows the group name.
            String title = adopteesEnabled ? adopteeService.topName(group).orElse(group.getName()) : group.getName();
            pushService.send(notificationSettings.recipients(others, NotificationSettingsService.Kind.CHAT, group), title, DisplayNameService.of(sender, names) + ": " + preview,
                "chat", Map.of("type", "chat", "groupId", String.valueOf(group.getId())));
        } catch (RuntimeException e) {
            // the message is already saved; the notification is only a courtesy
            org.slf4j.LoggerFactory.getLogger(ChatService.class).warn("Chat notification failed", e);
        }
    }

    private User requireMember(String email, LoreGroup group) {
        User user = userService.getByEmail(email);
        if (!groupMemberRepository.existsByGroupAndUser(group, user)) {
            throw new ApiException("group.notMember");
        }
        return user;
    }

    private ChatMessageResponse toResponse(ChatMessage m, Map<Long, String> names) {
        return new ChatMessageResponse(m.getId(), m.getContent(), m.getUser().getId(),
            DisplayNameService.of(m.getUser(), names),
            storage.avatarUrl(m.getUser()), m.getCreatedAt());
    }
}
