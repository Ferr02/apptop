package com.loreapp.loreapp.entity;

import jakarta.persistence.*;

/** One member's vote in an AdopteeVote. The database refuses a second vote from the same person. */
@Entity
@Table(name = "adoptee_ballots",
    uniqueConstraints = @UniqueConstraint(columnNames = {"vote_id", "voter_id"}))
public class AdopteeBallot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vote_id", nullable = false)
    private AdopteeVote vote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voter_id", nullable = false)
    private User voter;

    @Column(name = "in_favor", nullable = false)
    private boolean inFavor;

    public Long getId() { return id; }
    public AdopteeVote getVote() { return vote; }
    public void setVote(AdopteeVote vote) { this.vote = vote; }
    public User getVoter() { return voter; }
    public void setVoter(User voter) { this.voter = voter; }
    public boolean isInFavor() { return inFavor; }
    public void setInFavor(boolean inFavor) { this.inFavor = inFavor; }
}
