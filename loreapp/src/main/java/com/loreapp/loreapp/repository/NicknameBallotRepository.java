package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.NicknameBallot;
import com.loreapp.loreapp.entity.NicknameVote;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface NicknameBallotRepository extends JpaRepository<NicknameBallot, Long> {
    List<NicknameBallot> findByVote(NicknameVote vote);
    Optional<NicknameBallot> findByVoteAndVoter(NicknameVote vote, User voter);
    long countByVoteAndInFavor(NicknameVote vote, boolean inFavor);
}
