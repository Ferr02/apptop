package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.request.CreateGroupRequest;
import com.loreapp.loreapp.dto.response.GroupResponse;
import com.loreapp.loreapp.dto.response.GroupSearchResponse;
import com.loreapp.loreapp.dto.response.MemberResponse;
import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import com.loreapp.loreapp.repository.GroupRepository;
import com.loreapp.loreapp.repository.JoinRequestRepository;
import com.loreapp.loreapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class GroupService {

    @Autowired private GroupRepository groupRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private JoinRequestRepository joinRequestRepository;
    @Autowired private UserService userService;
    @Autowired private MediaStorage storage;
    @Autowired private DisplayNameService displayNames;

    public GroupResponse createGroup(String creatorEmail, CreateGroupRequest request) {
        User creator = userService.getByEmail(creatorEmail);
        LoreGroup group = new LoreGroup();
        group.setName(request.name());
        group.setDescription(request.description());
        group.setCreatedBy(creator);
        groupRepository.save(group);

        GroupMember member = new GroupMember();
        member.setGroup(group);
        member.setUser(creator);
        member.setRole("ADMIN");
        groupMemberRepository.save(member);

        return toResponse(group);
    }

    /** Search results: no information about who created the group, and the searcher's relation to each one. */
    public List<GroupSearchResponse> searchGroups(String email, String name) {
        User user = userService.getByEmail(email);
        Set<Long> memberOf = groupMemberRepository.findByUser(user).stream()
            .map(gm -> gm.getGroup().getId()).collect(Collectors.toSet());
        Set<Long> pending = joinRequestRepository.findByUser(user).stream()
            .map(r -> r.getGroup().getId()).collect(Collectors.toSet());
        return groupRepository.findByNameContainingIgnoreCase(name).stream()
            .map(group -> new GroupSearchResponse(
                group.getId(), group.getName(), group.getDescription(),
                storage.groupPhotoUrl(group.getPhotoPublicId(), group.getPhotoVersion(), group.getPhotoFormat()),
                memberOf.contains(group.getId()) ? "MEMBER" : pending.contains(group.getId()) ? "PENDING" : "NONE"))
            .toList();
    }

    public List<GroupResponse> getMyGroups(String email) {
        User user = userService.getByEmail(email);
        return groupMemberRepository.findByUser(user)
            .stream().map(gm -> toResponse(gm.getGroup())).toList();
    }

    /** Members only: the group's data (including who created it) is not for anybody who knows its id. */
    public GroupResponse getGroup(String email, Long groupId) {
        LoreGroup group = getGroupEntity(groupId);
        if (!isMember(email, groupId)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        return toResponse(group);
    }

    public void inviteMember(String requesterEmail, Long groupId, String usernameToInvite) {
        User requester = userService.getByEmail(requesterEmail);
        LoreGroup group = getGroupEntity(groupId);

        groupMemberRepository.findByGroupAndUser(group, requester)
            .orElseThrow(() -> new RuntimeException("No ets membre d'aquest grup"));

        User invitee = userRepository.findByUsername(usernameToInvite == null ? "" : usernameToInvite.trim())
            .orElseThrow(() -> new RuntimeException("Usuari no trobat"));

        if (groupMemberRepository.existsByGroupAndUser(group, invitee)) {
            throw new RuntimeException("L'usuari ja és membre del grup");
        }

        GroupMember newMember = new GroupMember();
        newMember.setGroup(group);
        newMember.setUser(invitee);
        newMember.setRole("MEMBER");
        groupMemberRepository.save(newMember);
    }

    /** Only the members of a group can see who else is in it. */
    public List<MemberResponse> getMembers(String requesterEmail, Long groupId) {
        LoreGroup group = getGroupEntity(groupId);
        if (!isMember(requesterEmail, groupId)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        Map<Long, String> names = displayNames.names(group);
        return groupMemberRepository.findByGroup(group).stream()
            .map(gm -> new MemberResponse(gm.getUser().getId(), DisplayNameService.of(gm.getUser(), names),
                gm.getUser().getDescription(), gm.getRole(), storage.avatarUrl(gm.getUser())))
            .toList();
    }

    /** Any member can change the group's picture; the previous one is removed from the cloud. */
    public GroupResponse setPhoto(String email, Long groupId, MultipartFile file) {
        User user = userService.getByEmail(email);
        LoreGroup group = getGroupEntity(groupId);
        if (!groupMemberRepository.existsByGroupAndUser(group, user)) {
            throw new RuntimeException("Només els membres del grup poden canviar la foto");
        }

        byte[] jpeg;
        try {
            jpeg = ImageNormalizer.toCleanJpeg(file.getBytes());
        } catch (IOException e) {
            throw new RuntimeException("No s'ha pogut llegir el fitxer");
        }

        String oldPublicId = group.getPhotoPublicId();
        MediaStorage.StoredImage image = storage.upload(jpeg, "loreapp/group-" + group.getId() + "/cover");
        group.setPhotoPublicId(image.publicId());
        group.setPhotoVersion(image.version());
        group.setPhotoFormat(image.format());
        try {
            groupRepository.save(group);
        } catch (RuntimeException e) {
            try { storage.delete(image.publicId()); } catch (RuntimeException ignored) { }
            throw e;
        }
        if (oldPublicId != null) {
            try { storage.delete(oldPublicId); } catch (RuntimeException ignored) { }
        }
        return toResponse(group);
    }

    public LoreGroup getGroupEntity(Long groupId) {
        return groupRepository.findById(groupId)
            .orElseThrow(() -> new RuntimeException("Grup no trobat"));
    }

    public boolean isMember(String email, Long groupId) {
        User user = userService.getByEmail(email);
        LoreGroup group = getGroupEntity(groupId);
        return groupMemberRepository.existsByGroupAndUser(group, user);
    }

    private GroupResponse toResponse(LoreGroup group) {
        return new GroupResponse(
            group.getId(),
            group.getName(),
            group.getDescription(),
            group.getCreatedBy().getUsername(),
            group.getCreatedAt(),
            storage.groupPhotoUrl(group.getPhotoPublicId(), group.getPhotoVersion(), group.getPhotoFormat()),
            storage.groupPhotoFullUrl(group.getPhotoPublicId(), group.getPhotoVersion(), group.getPhotoFormat()));
    }
}
