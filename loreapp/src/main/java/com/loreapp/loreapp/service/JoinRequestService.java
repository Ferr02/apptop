package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.JoinRequestResponse;
import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.JoinRequest;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import com.loreapp.loreapp.repository.JoinRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class JoinRequestService {

    @Autowired private JoinRequestRepository requestRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private MediaStorage storage;

    /** Anyone who is not in the group can ask to join it. One pending request per person and group. */
    public void request(String email, Long groupId) {
        User user = userService.getByEmail(email);
        LoreGroup group = groupService.getGroupEntity(groupId);
        if (groupMemberRepository.existsByGroupAndUser(group, user)) {
            throw new RuntimeException("Ja ets membre d'aquest grup");
        }
        if (requestRepository.findByGroupAndUser(group, user).isPresent()) {
            throw new RuntimeException("Ja has enviat una sol·licitud a aquest grup");
        }
        JoinRequest request = new JoinRequest();
        request.setGroup(group);
        request.setUser(user);
        requestRepository.save(request);
    }

    /** Takes back one's own request. */
    public void cancel(String email, Long groupId) {
        User user = userService.getByEmail(email);
        LoreGroup group = groupService.getGroupEntity(groupId);
        requestRepository.findByGroupAndUser(group, user).ifPresent(requestRepository::delete);
    }

    /** The pending requests, oldest first. Administrators only. */
    public List<JoinRequestResponse> list(String email, Long groupId) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        requireAdmin(userService.getByEmail(email), group);
        return requestRepository.findByGroupOrderByCreatedAtAsc(group).stream()
            .map(r -> new JoinRequestResponse(r.getId(), r.getUser().getId(), r.getUser().getUsername(),
                r.getUser().getDescription(), storage.avatarUrl(r.getUser()), r.getCreatedAt()))
            .toList();
    }

    /** The person becomes a member and the request disappears. Administrators only. */
    @Transactional
    public void accept(String email, Long requestId) {
        JoinRequest request = find(requestId);
        LoreGroup group = request.getGroup();
        requireAdmin(userService.getByEmail(email), group);
        if (!groupMemberRepository.existsByGroupAndUser(group, request.getUser())) {
            GroupMember member = new GroupMember();
            member.setGroup(group);
            member.setUser(request.getUser());
            member.setRole("MEMBER");
            groupMemberRepository.save(member);
        }
        requestRepository.delete(request);
    }

    /** The request disappears. Administrators only. */
    public void reject(String email, Long requestId) {
        JoinRequest request = find(requestId);
        requireAdmin(userService.getByEmail(email), request.getGroup());
        requestRepository.delete(request);
    }

    private JoinRequest find(Long requestId) {
        return requestRepository.findById(requestId)
            .orElseThrow(() -> new RuntimeException("Sol·licitud no trobada"));
    }

    private void requireAdmin(User user, LoreGroup group) {
        boolean admin = groupMemberRepository.findByGroupAndUser(group, user)
            .map(m -> "ADMIN".equals(m.getRole())).orElse(false);
        if (!admin) throw new RuntimeException("Només l'administrador del grup pot gestionar les sol·licituds");
    }
}
