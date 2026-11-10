package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.ChatMessageResponse;
import com.loreapp.loreapp.entity.ChatMessage;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.ChatMessageRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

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

    /**
     * Oldest first. With no parameter: the latest messages. With {@code after}: what is newer than that id (to
     * poll for news). With {@code before}: the page of messages just older than that id (to scroll back).
     */
    public List<ChatMessageResponse> list(String email, Long groupId, Long after, Long before) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        requireMember(email, group);

        List<ChatMessage> messages;
        if (after != null) {
            messages = messageRepository.findTop200ByGroupAndIdGreaterThanOrderByIdAsc(group, after);
        } else {
            messages = new ArrayList<>(before != null
                ? messageRepository.findTop50ByGroupAndIdLessThanOrderByIdDesc(group, before)
                : messageRepository.findTop50ByGroupOrderByIdDesc(group));
            Collections.reverse(messages);
        }
        Map<Long, String> names = displayNames.names(group);
        return messages.stream().map(m -> toResponse(m, names)).toList();
    }

    public ChatMessageResponse send(String email, Long groupId, String rawContent) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        User user = requireMember(email, group);

        String content = rawContent == null ? "" : rawContent.strip();
        if (content.isEmpty()) throw new RuntimeException("El missatge no pot estar buit");
        if (content.length() > MAX_LENGTH) {
            throw new RuntimeException("El missatge pot tindre com a màxim " + MAX_LENGTH + " caràcters");
        }

        ChatMessage message = new ChatMessage();
        message.setGroup(group);
        message.setUser(user);
        message.setContent(content);
        return toResponse(messageRepository.save(message), displayNames.names(group));
    }

    private User requireMember(String email, LoreGroup group) {
        User user = userService.getByEmail(email);
        if (!groupMemberRepository.existsByGroupAndUser(group, user)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        return user;
    }

    private ChatMessageResponse toResponse(ChatMessage m, Map<Long, String> names) {
        return new ChatMessageResponse(m.getId(), m.getContent(), m.getUser().getId(),
            DisplayNameService.of(m.getUser(), names),
            storage.avatarUrl(m.getUser()), m.getCreatedAt());
    }
}
