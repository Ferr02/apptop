package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "event_media")
public class EventMedia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by", nullable = false)
    private User uploadedBy;

    @Column(name = "public_id", nullable = false)
    private String publicId;

    @Column(nullable = false)
    private Long version;

    @Column(nullable = false)
    private String format;

    private int width;
    private int height;

    /** Marked by hand: everybody in the group appears in this photo (see GroupPhotoReminderService and the Wrapped). */
    @Column(name = "group_photo", nullable = false, columnDefinition = "boolean not null default false")
    private boolean groupPhoto = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Event getEvent() { return event; }
    public void setEvent(Event event) { this.event = event; }
    public User getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(User uploadedBy) { this.uploadedBy = uploadedBy; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public String getFormat() { return format; }
    public void setFormat(String format) { this.format = format; }
    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }
    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }
    public boolean isGroupPhoto() { return groupPhoto; }
    public void setGroupPhoto(boolean groupPhoto) { this.groupPhoto = groupPhoto; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
