package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.AdopteeVoteResponse;
import com.loreapp.loreapp.entity.Adoptee;
import com.loreapp.loreapp.entity.AdopteeBallot;
import com.loreapp.loreapp.entity.AdopteeVote;
import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.entity.VoteStatus;
import com.loreapp.loreapp.repository.AdopteeBallotRepository;
import com.loreapp.loreapp.repository.AdopteeRepository;
import com.loreapp.loreapp.repository.AdopteeVoteRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adopting someone is decided by the whole group. Everybody in it votes (the proposer's yes is automatic) and
 * it needs MORE than half of all the members saying yes: people who do not vote count as "no".
 * It is approved as soon as that majority is reached, and rejected as soon as it cannot be reached any more
 * or when the time is up. A rejected proposal deletes its picture. There is no background job: a proposal that
 * has run out of time is closed the next time somebody looks at it.
 */
@Service
public class AdopteeVoteService {

    @Value("${adoptee.vote-hours:24}") private long voteHours;

    @Autowired private AdopteeVoteRepository voteRepository;
    @Autowired private AdopteeBallotRepository ballotRepository;
    @Autowired private AdopteeRepository adopteeRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private DisplayNameService displayNames;
    @Autowired private MediaStorage storage;

    /** Any member can propose an adoption. The photo is optional. */
    @Transactional
    public AdopteeVoteResponse propose(String email, Long groupId, String rawName, String rawDescription, MultipartFile file) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        User me = requireMember(email, group);

        String name = rawName == null ? "" : rawName.trim().replaceAll("\\s+", " ");
        if (name.isEmpty()) throw new RuntimeException("L'adoptat necessita un nom");
        if (name.length() > AdopteeService.MAX_NAME_LENGTH) {
            throw new RuntimeException("El nom pot tindre com a màxim " + AdopteeService.MAX_NAME_LENGTH + " caràcters");
        }
        String description = rawDescription == null ? "" : rawDescription.trim();
        if (description.length() > AdopteeService.MAX_DESCRIPTION_LENGTH) {
            throw new RuntimeException("La descripció pot tindre com a màxim " + AdopteeService.MAX_DESCRIPTION_LENGTH + " caràcters");
        }
        if (adopteeRepository.countByGroup(group) >= AdopteeService.MAX_PER_GROUP) {
            throw new RuntimeException("El grup ja té " + AdopteeService.MAX_PER_GROUP + " adoptats");
        }
        resolveDue(group);
        if (voteRepository.existsByGroupAndStatusAndNameIgnoreCase(group, VoteStatus.OPEN, name)) {
            throw new RuntimeException("Ja hi ha una votació oberta per adoptar «" + name + "»");
        }

        // Check the picture before anything is uploaded.
        byte[] jpeg = null;
        if (file != null && !file.isEmpty()) {
            try {
                jpeg = ImageNormalizer.toCleanJpeg(file.getBytes());
            } catch (IOException e) {
                throw new RuntimeException("No s'ha pogut llegir el fitxer");
            }
        }

        AdopteeVote vote = new AdopteeVote();
        vote.setGroup(group);
        vote.setProposedBy(me);
        vote.setName(name);
        vote.setDescription(description.isEmpty() ? null : description);
        vote.setEndsAt(LocalDateTime.now().plusHours(voteHours));

        MediaStorage.StoredImage image = null;
        if (jpeg != null) {
            image = storage.upload(jpeg, "loreapp/group-" + group.getId() + "/adoptees");
            vote.setPhotoPublicId(image.publicId());
            vote.setPhotoVersion(image.version());
            vote.setPhotoFormat(image.format());
        }
        try {
            voteRepository.save(vote);
            saveBallot(vote, me, true);   // whoever proposes it votes yes
            resolve(vote);
        } catch (RuntimeException e) {
            if (image != null) {
                try { storage.delete(image.publicId()); } catch (RuntimeException ignored) { }
            }
            throw e;
        }
        return toResponse(vote, me, displayNames.names(group));
    }

    @Transactional
    public AdopteeVoteResponse vote(String email, Long voteId, boolean inFavor) {
        AdopteeVote vote = voteRepository.findById(voteId)
            .orElseThrow(() -> new RuntimeException("Votació no trobada"));
        LoreGroup group = vote.getGroup();
        User me = requireMember(email, group);

        resolveIfDue(vote);
        if (vote.getStatus() != VoteStatus.OPEN) {
            throw new RuntimeException("La votació ja ha acabat");
        }
        saveBallot(vote, me, inFavor);
        resolve(vote);
        return toResponse(vote, me, displayNames.names(group));
    }

    /** Open proposals of the group. Every member sees them, the proposer included. */
    @Transactional
    public List<AdopteeVoteResponse> list(String email, Long groupId) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        User me = requireMember(email, group);
        resolveDue(group);
        Map<Long, String> names = displayNames.names(group);
        return voteRepository.findByGroupAndStatus(group, VoteStatus.OPEN).stream()
            .sorted(Comparator.comparing(AdopteeVote::getEndsAt))
            .map(v -> toResponse(v, me, names))
            .toList();
    }

    /** Proposals waiting for the viewer's vote, in every group they belong to (drives the badge on "Perfil"). */
    @Transactional
    public List<AdopteeVoteResponse> pendingForMe(String email) {
        User me = userService.getByEmail(email);
        List<AdopteeVote> pending = new ArrayList<>();
        Map<Long, Map<Long, String>> namesByGroup = new HashMap<>();
        for (GroupMember membership : groupMemberRepository.findByUser(me)) {
            LoreGroup group = membership.getGroup();
            resolveDue(group);
            namesByGroup.put(group.getId(), displayNames.names(group));
            for (AdopteeVote v : voteRepository.findByGroupAndStatus(group, VoteStatus.OPEN)) {
                if (ballotRepository.findByVoteAndVoter(v, me).isEmpty()) pending.add(v);
            }
        }
        return pending.stream()
            .sorted(Comparator.comparing(AdopteeVote::getEndsAt))
            .map(v -> toResponse(v, me, namesByGroup.get(v.getGroup().getId())))
            .toList();
    }

    // ---------- Counting ----------

    private void saveBallot(AdopteeVote vote, User voter, boolean inFavor) {
        AdopteeBallot ballot = ballotRepository.findByVoteAndVoter(vote, voter).orElseGet(() -> {
            AdopteeBallot b = new AdopteeBallot();
            b.setVote(vote);
            b.setVoter(voter);
            return b;
        });
        ballot.setInFavor(inFavor);
        ballotRepository.save(ballot);
    }

    private void resolveDue(LoreGroup group) {
        voteRepository
            .findByGroupAndStatusAndEndsAtLessThanEqual(group, VoteStatus.OPEN, LocalDateTime.now())
            .forEach(this::resolve);
    }

    private void resolveIfDue(AdopteeVote vote) {
        if (vote.getStatus() == VoteStatus.OPEN && !LocalDateTime.now().isBefore(vote.getEndsAt())) {
            resolve(vote);
        }
    }

    private void resolve(AdopteeVote vote) {
        if (vote.getStatus() != VoteStatus.OPEN) return;
        long voters = voters(vote.getGroup());
        long yes = ballotRepository.countByVoteAndInFavor(vote, true);
        long no = ballotRepository.countByVoteAndInFavor(vote, false);
        boolean timeIsUp = !LocalDateTime.now().isBefore(vote.getEndsAt());

        if (yes * 2 > voters) {
            approve(vote);
        } else if (no * 2 >= voters || timeIsUp) {
            // "More than half yes" can no longer be reached (or there is no time left).
            reject(vote);
        } else {
            return;
        }
        voteRepository.save(vote);
    }

    private void approve(AdopteeVote vote) {
        // The group may have filled up while the vote was open.
        if (adopteeRepository.countByGroup(vote.getGroup()) >= AdopteeService.MAX_PER_GROUP) {
            reject(vote);
            return;
        }
        Adoptee adoptee = new Adoptee();
        adoptee.setGroup(vote.getGroup());
        adoptee.setAdoptedBy(vote.getProposedBy());
        adoptee.setName(vote.getName());
        adoptee.setDescription(vote.getDescription());
        adoptee.setPhotoPublicId(vote.getPhotoPublicId());
        adoptee.setPhotoVersion(vote.getPhotoVersion());
        adoptee.setPhotoFormat(vote.getPhotoFormat());
        adopteeRepository.save(adoptee);
        vote.setStatus(VoteStatus.APPROVED);
    }

    private void reject(AdopteeVote vote) {
        vote.setStatus(VoteStatus.REJECTED);
        if (vote.getPhotoPublicId() != null) {
            try { storage.delete(vote.getPhotoPublicId()); } catch (RuntimeException ignored) { }
        }
    }

    /** Everybody in the group votes. */
    private long voters(LoreGroup group) {
        return Math.max(1, groupMemberRepository.findByGroup(group).size());
    }

    // ---------- Helpers ----------

    private User requireMember(String email, LoreGroup group) {
        User user = userService.getByEmail(email);
        if (!groupMemberRepository.existsByGroupAndUser(group, user)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        return user;
    }

    private AdopteeVoteResponse toResponse(AdopteeVote v, User viewer, Map<Long, String> names) {
        Boolean myVote = ballotRepository.findByVoteAndVoter(v, viewer).map(AdopteeBallot::isInFavor).orElse(null);
        return new AdopteeVoteResponse(
            v.getId(), v.getGroup().getId(), v.getGroup().getName(), v.getName(), v.getDescription(),
            storage.adopteePhotoUrl(v.getPhotoPublicId(), v.getPhotoVersion(), v.getPhotoFormat()),
            storage.adopteePhotoFullUrl(v.getPhotoPublicId(), v.getPhotoVersion(), v.getPhotoFormat()),
            DisplayNameService.of(v.getProposedBy(), names), v.getEndsAt(),
            (int) ballotRepository.countByVoteAndInFavor(v, true),
            (int) ballotRepository.countByVoteAndInFavor(v, false),
            (int) voters(v.getGroup()), myVote, v.getStatus().name());
    }
}
