package com.loreapp.loreapp.service;

import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.NicknameVote;
import com.loreapp.loreapp.entity.VoteStatus;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.NicknameVoteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Decides which name is shown for a person inside a group: the real username, or the nickname that the
 * group has voted for while it is still active. Every response that shows a name inside a group goes through here.
 */
@Service
public class DisplayNameService {

    @Autowired private NicknameVoteRepository voteRepository;

    /** Active nicknames of the group (userId → nickname), in a single query. Ask once per request, not once per person. */
    public Map<Long, String> names(LoreGroup group) {
        Map<Long, String> result = new HashMap<>();
        List<NicknameVote> active = voteRepository
            .findByGroupAndStatusAndActiveUntilAfter(group, VoteStatus.APPROVED, LocalDateTime.now());
        for (NicknameVote vote : active) {
            result.put(vote.getTarget().getId(), vote.getText());
        }
        return result;
    }

    /** The name to show for this user, given the map from {@link #names}. */
    public static String of(User user, Map<Long, String> names) {
        return names.getOrDefault(user.getId(), user.getUsername());
    }

    /** The vote that is making this person's nickname active right now, if any. */
    public Optional<NicknameVote> active(LoreGroup group, User user) {
        return voteRepository
            .findByGroupAndTargetAndStatusAndActiveUntilAfter(group, user, VoteStatus.APPROVED, LocalDateTime.now())
            .stream().findFirst();
    }
}
