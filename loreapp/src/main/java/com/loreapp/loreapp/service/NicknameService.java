package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.GroupNicknamesResponse;
import com.loreapp.loreapp.dto.response.MemberProfileResponse;
import com.loreapp.loreapp.dto.response.NicknameResponse;
import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.Nickname;
import com.loreapp.loreapp.entity.NicknameVote;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import com.loreapp.loreapp.repository.NicknameRepository;
import com.loreapp.loreapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class NicknameService {

    public static final int MAX_LENGTH = 30;
    public static final int MAX_PER_PERSON = 15;

    @Autowired private NicknameRepository nicknameRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private MediaStorage storage;
    @Autowired private DisplayNameService displayNames;

    /** Profile of another member of the group, with the nicknames the group has given them. */
    public MemberProfileResponse profile(String email, Long groupId, Long userId) {
        Context ctx = context(email, groupId, userId);
        Map<Long, String> names = displayNames.names(ctx.group());
        List<NicknameResponse> nicknames = nicknameRepository
            .findByGroupAndTargetOrderByCreatedAtAsc(ctx.group(), ctx.target()).stream()
            .map(n -> toResponse(n, ctx.viewer(), names))
            .toList();
        // While a voted nickname is active it is the name, and the real one goes small next to it.
        Optional<NicknameVote> active = displayNames.active(ctx.group(), ctx.target());
        return new MemberProfileResponse(
            ctx.target().getId(), DisplayNameService.of(ctx.target(), names), ctx.target().getDescription(),
            ctx.targetMembership().getRole(), ctx.targetMembership().getJoinedAt(),
            ctx.viewer().getId().equals(ctx.target().getId()),
            storage.avatarUrl(ctx.target()), storage.avatarFullUrl(ctx.target()), nicknames,
            active.isPresent() ? ctx.target().getUsername() : null,
            active.map(NicknameVote::getActiveUntil).orElse(null));
    }

    public NicknameResponse add(String email, Long groupId, Long userId, String rawText) {
        Context ctx = context(email, groupId, userId);
        if (ctx.viewer().getId().equals(ctx.target().getId())) {
            throw new RuntimeException("No et pots posar malnoms a tu mateix");
        }
        String text = rawText == null ? "" : rawText.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) throw new RuntimeException("El malnom no pot estar buit");
        if (text.length() > MAX_LENGTH) {
            throw new RuntimeException("El malnom pot tindre com a màxim " + MAX_LENGTH + " caràcters");
        }

        List<Nickname> existing = nicknameRepository.findByGroupAndTargetOrderByCreatedAtAsc(ctx.group(), ctx.target());
        if (existing.size() >= MAX_PER_PERSON) {
            throw new RuntimeException("Aquesta persona ja té " + MAX_PER_PERSON + " malnoms");
        }
        if (existing.stream().anyMatch(n -> n.getText().equalsIgnoreCase(text))) {
            throw new RuntimeException("Aquest malnom ja existeix");
        }

        Nickname nickname = new Nickname();
        nickname.setGroup(ctx.group());
        nickname.setTarget(ctx.target());
        nickname.setAuthor(ctx.viewer());
        nickname.setText(text);
        return toResponse(nicknameRepository.save(nickname), ctx.viewer(), displayNames.names(ctx.group()));
    }

    /** Any member of the group, but never the person who carries the nickname. */
    public void delete(String email, Long nicknameId) {
        Nickname nickname = nicknameRepository.findById(nicknameId)
            .orElseThrow(() -> new RuntimeException("Malnom no trobat"));
        User viewer = userService.getByEmail(email);
        if (!groupMemberRepository.existsByGroupAndUser(nickname.getGroup(), viewer)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        if (!canDelete(nickname, viewer)) {
            throw new RuntimeException("No pots esborrar aquest malnom");
        }
        nicknameRepository.delete(nickname);
    }

    /** The viewer's own nicknames, by group. They can read them but not change them, nor see who proposed them. */
    public List<GroupNicknamesResponse> mine(String email) {
        User me = userService.getByEmail(email);
        Map<Long, List<NicknameResponse>> byGroup = new LinkedHashMap<>();
        Map<Long, String> names = new LinkedHashMap<>();
        for (Nickname n : nicknameRepository.findByTargetOrderByCreatedAtAsc(me)) {
            Long groupId = n.getGroup().getId();
            names.put(groupId, n.getGroup().getName());
            byGroup.computeIfAbsent(groupId, id -> new ArrayList<>())
                .add(new NicknameResponse(n.getId(), n.getText(), null, false, n.getCreatedAt()));
        }
        List<GroupNicknamesResponse> result = new ArrayList<>();
        byGroup.forEach((groupId, list) -> result.add(new GroupNicknamesResponse(groupId, names.get(groupId), list)));
        return result;
    }

    private NicknameResponse toResponse(Nickname n, User viewer, Map<Long, String> names) {
        boolean viewerIsTarget = viewer.getId().equals(n.getTarget().getId());
        return new NicknameResponse(
            n.getId(), n.getText(),
            viewerIsTarget ? null : DisplayNameService.of(n.getAuthor(), names),
            canDelete(n, viewer),
            n.getCreatedAt());
    }

    /** Any member of the group can delete any nickname, except the person who carries it. */
    private boolean canDelete(Nickname n, User viewer) {
        return !viewer.getId().equals(n.getTarget().getId());
    }

    private record Context(User viewer, LoreGroup group, User target, GroupMember targetMembership) {}

    // Both the viewer and the person they look at must belong to the group.
    private Context context(String email, Long groupId, Long userId) {
        User viewer = userService.getByEmail(email);
        LoreGroup group = groupService.getGroupEntity(groupId);
        if (!groupMemberRepository.existsByGroupAndUser(group, viewer)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        User target = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("Usuari no trobat"));
        GroupMember targetMembership = groupMemberRepository.findByGroupAndUser(group, target)
            .orElseThrow(() -> new RuntimeException("Aquesta persona no és del grup"));
        return new Context(viewer, group, target, targetMembership);
    }
}
