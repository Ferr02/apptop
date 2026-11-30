package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "lore_groups")
public class LoreGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "photo_public_id")
    private String photoPublicId;

    @Column(name = "photo_version")
    private Long photoVersion;

    @Column(name = "photo_format")
    private String photoFormat;

    /** The year for which the "no group photo yet" reminder was already sent (so it goes out once a year). */
    @Column(name = "group_photo_reminder_year")
    private Integer groupPhotoReminderYear;

    public Integer getGroupPhotoReminderYear() { return groupPhotoReminderYear; }
    public void setGroupPhotoReminderYear(Integer year) { this.groupPhotoReminderYear = year; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getPhotoPublicId() { return photoPublicId; }
    public void setPhotoPublicId(String photoPublicId) { this.photoPublicId = photoPublicId; }
    public Long getPhotoVersion() { return photoVersion; }
    public void setPhotoVersion(Long photoVersion) { this.photoVersion = photoVersion; }
    public String getPhotoFormat() { return photoFormat; }
    public void setPhotoFormat(String photoFormat) { this.photoFormat = photoFormat; }
}
