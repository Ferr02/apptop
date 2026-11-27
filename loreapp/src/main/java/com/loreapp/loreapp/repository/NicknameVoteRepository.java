package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.NicknameVote;
import com.loreapp.loreapp.entity.VoteStatus;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface NicknameVoteRepository extends JpaRepository<NicknameVote, Long> {
    List<NicknameVote> findByTarget(User target);
    List<NicknameVote> findByGroupAndStatus(LoreGroup group, VoteStatus status);
    List<NicknameVote> findByGroupAndStatusAndEndsAtLessThanEqual(LoreGroup group, VoteStatus status, LocalDateTime now);
    List<NicknameVote> findByGroupAndStatusAndActiveUntilAfter(LoreGroup group, VoteStatus status, LocalDateTime now);
    List<NicknameVote> findByGroupAndTargetAndStatusAndActiveUntilAfter(LoreGroup group, User target, VoteStatus status, LocalDateTime now);
    boolean existsByGroupAndTargetAndStatus(LoreGroup group, User target, VoteStatus status);
}
