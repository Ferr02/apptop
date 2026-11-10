package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Someone (or something) the group has adopted. It collects points from the members' actions. */
@Entity
@Table(name = "adoptees")
public class Adoptee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private LoreGroup group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "adopted_by_id", nullable = false)
    private User adoptedBy;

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

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public LoreGroup getGroup() { return group; }
    public void setGroup(LoreGroup group) { this.group = group; }
    public User getAdoptedBy() { return adoptedBy; }
    public void setAdoptedBy(User adoptedBy) { this.adoptedBy = adoptedBy; }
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
    public LocalDateTime getCreatedAt() { return createdAt; }
}
