package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.AdopteeResponse;
import com.loreapp.loreapp.entity.Adoptee;
import com.loreapp.loreapp.entity.AdopteeAction;
import com.loreapp.loreapp.entity.AdopteeActionType;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.AdopteeActionRepository;
import com.loreapp.loreapp.repository.AdopteeRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class AdopteeService {

    public static final int MAX_NAME_LENGTH = 60;
    public static final int MAX_DESCRIPTION_LENGTH = 500;
    public static final int MAX_PER_GROUP = 100;

    @Autowired private AdopteeRepository adopteeRepository;
    @Autowired private AdopteeActionRepository actionRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private MediaStorage storage;
    @Autowired private DisplayNameService displayNames;

    /** The group's adoptees, from most to fewest points (ties: the oldest adoption first). Members only. */
    public List<AdopteeResponse> list(String email, Long groupId) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        requireMember(email, group);

        Map<Long, Long> points = pointsByAdoptee(group);
        Map<Long, String> names = displayNames.names(group);
        return adopteeRepository.findByGroup(group).stream()
            .map(a -> toResponse(a, points.getOrDefault(a.getId(), 0L), names))
            .sorted(Comparator.comparingLong(AdopteeResponse::points).reversed()
                .thenComparing(AdopteeResponse::createdAt)
                .thenComparing(AdopteeResponse::id))
            .toList();
    }

    /** Name of the group's leading adoptee (most points; ties: the oldest adoption), or empty if it has none. */
    public Optional<String> topName(LoreGroup group) {
        Map<Long, Long> points = pointsByAdoptee(group);
        return adopteeRepository.findByGroup(group).stream()
            .max(Comparator.comparingLong((Adoptee a) -> points.getOrDefault(a.getId(), 0L))
                .thenComparing(Comparator.comparing(Adoptee::getCreatedAt).reversed())
                .thenComparing(Comparator.comparing(Adoptee::getId).reversed()))
            .map(Adoptee::getName);
    }

    private Map<Long, Long> pointsByAdoptee(LoreGroup group) {
        Map<Long, Long> points = new HashMap<>();
        for (Object[] row : actionRepository.pointsByAdoptee(group)) {
            points.put((Long) row[0], ((Number) row[1]).longValue());
        }
        return points;
    }

    /** Sighting (+1), interaction (+2) or masterclass (+3). Returns the adoptee with its new total. */
    public AdopteeResponse act(String email, Long adopteeId, String rawType) {
        Adoptee adoptee = adopteeRepository.findById(adopteeId)
            .orElseThrow(() -> new RuntimeException("Adoptat no trobat"));
        User user = requireMember(email, adoptee.getGroup());

        AdopteeActionType type;
        try {
            type = AdopteeActionType.valueOf(rawType == null ? "" : rawType.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Acció desconeguda");
        }

        AdopteeAction action = new AdopteeAction();
        action.setAdoptee(adoptee);
        action.setUser(user);
        action.setType(type);
        action.setPoints(type.getPoints());
        actionRepository.save(action);

        return toResponse(adoptee, actionRepository.totalPoints(adoptee), displayNames.names(adoptee.getGroup()));
    }

    private User requireMember(String email, LoreGroup group) {
        User user = userService.getByEmail(email);
        if (!groupMemberRepository.existsByGroupAndUser(group, user)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        return user;
    }

    private AdopteeResponse toResponse(Adoptee a, long points, Map<Long, String> names) {
        return new AdopteeResponse(
            a.getId(), a.getName(), a.getDescription(),
            storage.adopteePhotoUrl(a.getPhotoPublicId(), a.getPhotoVersion(), a.getPhotoFormat()),
            storage.adopteePhotoFullUrl(a.getPhotoPublicId(), a.getPhotoVersion(), a.getPhotoFormat()),
            points, DisplayNameService.of(a.getAdoptedBy(), names), a.getCreatedAt());
    }
}
