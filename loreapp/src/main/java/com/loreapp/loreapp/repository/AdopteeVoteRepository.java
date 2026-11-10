package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.AdopteeVote;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.VoteStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface AdopteeVoteRepository extends JpaRepository<AdopteeVote, Long> {
    List<AdopteeVote> findByGroupAndStatus(LoreGroup group, VoteStatus status);
    List<AdopteeVote> findByGroupAndStatusAndEndsAtLessThanEqual(LoreGroup group, VoteStatus status, LocalDateTime now);
    boolean existsByGroupAndStatusAndNameIgnoreCase(LoreGroup group, VoteStatus status, String name);
}
