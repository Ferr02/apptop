package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * A proposal to adopt someone. Nothing is adopted until the group votes yes: when it is approved an
 * {@link Adoptee} is created from these data (the picture is already uploaded and moves to it); when it is
 * rejected the picture is deleted.
 */
@Entity
@Table(name = "adoptee_votes")
public class AdopteeVote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private LoreGroup group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proposed_by", nullable = false)
    private User proposedBy;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "photo_public_id")
    private String photoPublicId;

    @Column(name = "photo_version")
    private Long photoVersion;

    @Column(name = "photo_format")
    private String photoFormat;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VoteStatus status = VoteStatus.OPEN;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // Last moment to vote.
    @Column(name = "ends_at", nullable = false)
    private LocalDateTime endsAt;

    public Long getId() { return id; }
    public LoreGroup getGroup() { return group; }
    public void setGroup(LoreGroup group) { this.group = group; }
    public User getProposedBy() { return proposedBy; }
    public void setProposedBy(User proposedBy) { this.proposedBy = proposedBy; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getPhotoPublicId() { return photoPublicId; }
    public void setPhotoPublicId(String photoPublicId) { this.photoPublicId = photoPublicId; }
    public Long getPhotoVersion() { return photoVersion; }
    public void setPhotoVersion(Long photoVersion) { this.photoVersion = photoVersion; }
    public String getPhotoFormat() { return photoFormat; }
    public void setPhotoFormat(String photoFormat) { this.photoFormat = photoFormat; }
    public VoteStatus getStatus() { return status; }
    public void setStatus(VoteStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getEndsAt() { return endsAt; }
    public void setEndsAt(LocalDateTime endsAt) { this.endsAt = endsAt; }
}
