package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.AdopteeBallot;
import com.loreapp.loreapp.entity.AdopteeVote;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AdopteeBallotRepository extends JpaRepository<AdopteeBallot, Long> {
    Optional<AdopteeBallot> findByVoteAndVoter(AdopteeVote vote, User voter);
    long countByVoteAndInFavor(AdopteeVote vote, boolean inFavor);
}
