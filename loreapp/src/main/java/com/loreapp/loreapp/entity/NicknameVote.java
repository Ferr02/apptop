package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * A vote to show a nickname instead of a member's name, for a while, inside one group.
 * The text is copied from the nickname on purpose: deleting the nickname later does not break the vote.
 */
@Entity
@Table(name = "nickname_votes")
public class NicknameVote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private LoreGroup group;

    // The person who would carry the nickname. They cannot see the vote nor vote in it.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_id", nullable = false)
    private User target;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proposed_by", nullable = false)
    private User proposedBy;

    @Column(nullable = false, length = 40)
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VoteStatus status = VoteStatus.OPEN;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // Last moment to vote.
    @Column(name = "ends_at", nullable = false)
    private LocalDateTime endsAt;

    // Only when APPROVED: the nickname is shown until this moment.
    @Column(name = "active_until")
    private LocalDateTime activeUntil;

    public Long getId() { return id; }
    public LoreGroup getGroup() { return group; }
    public void setGroup(LoreGroup group) { this.group = group; }
    public User getTarget() { return target; }
    public void setTarget(User target) { this.target = target; }
    public User getProposedBy() { return proposedBy; }
    public void setProposedBy(User proposedBy) { this.proposedBy = proposedBy; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public VoteStatus getStatus() { return status; }
    public void setStatus(VoteStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getEndsAt() { return endsAt; }
    public void setEndsAt(LocalDateTime endsAt) { this.endsAt = endsAt; }
    public LocalDateTime getActiveUntil() { return activeUntil; }
    public void setActiveUntil(LocalDateTime activeUntil) { this.activeUntil = activeUntil; }
}
