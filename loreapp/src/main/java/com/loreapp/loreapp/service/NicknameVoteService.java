package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.NicknameVoteResponse;
import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.Nickname;
import com.loreapp.loreapp.entity.NicknameBallot;
import com.loreapp.loreapp.entity.NicknameVote;
import com.loreapp.loreapp.entity.VoteStatus;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import com.loreapp.loreapp.repository.NicknameBallotRepository;
import com.loreapp.loreapp.repository.NicknameRepository;
import com.loreapp.loreapp.repository.NicknameVoteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Votes to show a member's nickname instead of their name.
 *
 * Voters: everybody in the group except the person who would get the nickname (N people).
 * Approved as soon as half or more of the N vote yes. Rejected as soon as it cannot reach half any more,
 * or when the time is up (people who did not vote count as "no").
 * There is no background job: a vote that has run out of time is closed the next time somebody looks at it.
 */
@Service
public class NicknameVoteService {

    @Value("${nickname.vote-hours:24}") private long voteHours;
    @Value("${nickname.effect-minutes:5}") private long effectMinutes;

    @Autowired private NicknameVoteRepository voteRepository;
    @Autowired private NicknameBallotRepository ballotRepository;
    @Autowired private NicknameRepository nicknameRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private DisplayNameService displayNames;

    @Transactional
    public NicknameVoteResponse propose(String email, Long groupId, Long nicknameId) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        User me = requireMember(email, group);

        Nickname nickname = nicknameRepository.findById(nicknameId)
            .orElseThrow(() -> new RuntimeException("Malnom no trobat"));
        if (!nickname.getGroup().getId().equals(group.getId())) {
            throw new RuntimeException("Aquest malnom no és d'aquest grup");
        }
        User target = nickname.getTarget();
        if (target.getId().equals(me.getId())) {
            throw new RuntimeException("No pots votar un malnom per a tu mateix");
        }

        resolveDue(group);
        if (voteRepository.existsByGroupAndTargetAndStatus(group, target, VoteStatus.OPEN)) {
            throw new RuntimeException("Ja hi ha una votació oberta per a aquesta persona");
        }
        if (displayNames.active(group, target).isPresent()) {
            throw new RuntimeException("Aquesta persona ja du un malnom actiu");
        }

        NicknameVote vote = new NicknameVote();
        vote.setGroup(group);
        vote.setTarget(target);
        vote.setProposedBy(me);
        vote.setText(nickname.getText());
        vote.setEndsAt(LocalDateTime.now().plusHours(voteHours));
        voteRepository.save(vote);

        // Whoever proposes it votes yes.
        saveBallot(vote, me, true);
        resolve(vote);
        return toResponse(vote, me, displayNames.names(group));
    }

    @Transactional
    public NicknameVoteResponse vote(String email, Long voteId, boolean inFavor) {
        NicknameVote vote = voteRepository.findById(voteId).orElseThrow(this::notFound);
        LoreGroup group = vote.getGroup();
        User me = requireMember(email, group);
        // The person who would get the nickname must not even know the vote exists.
        if (vote.getTarget().getId().equals(me.getId())) throw notFound();

        resolveIfDue(vote);
        if (vote.getStatus() != VoteStatus.OPEN) {
            throw new RuntimeException("La votació ja ha acabat");
        }
        saveBallot(vote, me, inFavor);
        resolve(vote);
        return toResponse(vote, me, displayNames.names(group));
    }

    /** Open votes of the group, except the ones about the viewer. */
    @Transactional
    public List<NicknameVoteResponse> list(String email, Long groupId) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        User me = requireMember(email, group);
        resolveDue(group);
        Map<Long, String> names = displayNames.names(group);
        return voteRepository.findByGroupAndStatus(group, VoteStatus.OPEN).stream()
            .filter(v -> !v.getTarget().getId().equals(me.getId()))
            .sorted(Comparator.comparing(NicknameVote::getEndsAt))
            .map(v -> toResponse(v, me, names))
            .toList();
    }

    /**
     * What is waiting for the viewer's vote, in every group they belong to: open votes that are not about them
     * and in which they have not voted yet. The app polls this to show a badge on the "Perfil" tab.
     */
    @Transactional
    public List<NicknameVoteResponse> pendingForMe(String email) {
        User me = userService.getByEmail(email);
        List<NicknameVote> pending = new ArrayList<>();
        Map<Long, Map<Long, String>> namesByGroup = new HashMap<>();
        for (GroupMember membership : groupMemberRepository.findByUser(me)) {
            LoreGroup group = membership.getGroup();
            resolveDue(group);
            namesByGroup.put(group.getId(), displayNames.names(group));
            for (NicknameVote v : voteRepository.findByGroupAndStatus(group, VoteStatus.OPEN)) {
                boolean aboutMe = v.getTarget().getId().equals(me.getId());
                if (!aboutMe && ballotRepository.findByVoteAndVoter(v, me).isEmpty()) pending.add(v);
            }
        }
        return pending.stream()
            .sorted(Comparator.comparing(NicknameVote::getEndsAt))
            .map(v -> toResponse(v, me, namesByGroup.get(v.getGroup().getId())))
            .toList();
    }

    // ---------- Counting ----------

    private void saveBallot(NicknameVote vote, User voter, boolean inFavor) {
        NicknameBallot ballot = ballotRepository.findByVoteAndVoter(vote, voter).orElseGet(() -> {
            NicknameBallot b = new NicknameBallot();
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

    private void resolveIfDue(NicknameVote vote) {
        if (vote.getStatus() == VoteStatus.OPEN && !LocalDateTime.now().isBefore(vote.getEndsAt())) {
            resolve(vote);
        }
    }

    private void resolve(NicknameVote vote) {
        if (vote.getStatus() != VoteStatus.OPEN) return;
        long voters = voters(vote.getGroup());
        long yes = ballotRepository.countByVoteAndInFavor(vote, true);
        long no = ballotRepository.countByVoteAndInFavor(vote, false);
        boolean timeIsUp = !LocalDateTime.now().isBefore(vote.getEndsAt());

        if (yes * 2 >= voters) {
            vote.setStatus(VoteStatus.APPROVED);
            vote.setActiveUntil(LocalDateTime.now().plusMinutes(effectMinutes));
        } else if (no * 2 > voters || timeIsUp) {
            vote.setStatus(VoteStatus.REJECTED);
        } else {
            return;
        }
        voteRepository.save(vote);
    }

    /** Everybody in the group except the person the vote is about. */
    private long voters(LoreGroup group) {
        return Math.max(1, groupMemberRepository.findByGroup(group).size() - 1);
    }

    // ---------- Helpers ----------

    private User requireMember(String email, LoreGroup group) {
        User user = userService.getByEmail(email);
        if (!groupMemberRepository.existsByGroupAndUser(group, user)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        return user;
    }

    private RuntimeException notFound() {
        return new RuntimeException("Votació no trobada");
    }

    private NicknameVoteResponse toResponse(NicknameVote v, User viewer, Map<Long, String> names) {
        Boolean myVote = ballotRepository.findByVoteAndVoter(v, viewer).map(NicknameBallot::isInFavor).orElse(null);
        return new NicknameVoteResponse(
            v.getId(), v.getGroup().getId(), v.getGroup().getName(),
            v.getTarget().getId(), v.getTarget().getUsername(), v.getText(),
            DisplayNameService.of(v.getProposedBy(), names), v.getEndsAt(),
            (int) ballotRepository.countByVoteAndInFavor(v, true),
            (int) ballotRepository.countByVoteAndInFavor(v, false),
            (int) voters(v.getGroup()), myVote, v.getStatus().name());
    }
}
