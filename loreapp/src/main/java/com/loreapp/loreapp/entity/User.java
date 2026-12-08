package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "photo_public_id")
    private String photoPublicId;

    @Column(name = "photo_version")
    private Long photoVersion;

    @Column(name = "photo_format")
    private String photoFormat;

    // Which push notifications the user wants (see NotificationSettingsService).
    @Column(name = "notify_chat", nullable = false, columnDefinition = "boolean not null default true")
    private boolean notifyChat = true;

    @Column(name = "notify_plans", nullable = false, columnDefinition = "boolean not null default true")
    private boolean notifyPlans = true;

    @Column(name = "notify_group_photo", nullable = false, columnDefinition = "boolean not null default true")
    private boolean notifyGroupPhoto = true;

    @Column(name = "notify_activity", nullable = false, columnDefinition = "boolean not null default true")
    private boolean notifyActivity = true;

    /** The language of their app ("en", "ca"...), for the notifications. Null until their phone says it. */
    @Column(length = 8)
    private String language;

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getPhotoPublicId() { return photoPublicId; }
    public void setPhotoPublicId(String photoPublicId) { this.photoPublicId = photoPublicId; }
    public Long getPhotoVersion() { return photoVersion; }
    public void setPhotoVersion(Long photoVersion) { this.photoVersion = photoVersion; }
    public String getPhotoFormat() { return photoFormat; }
    public void setPhotoFormat(String photoFormat) { this.photoFormat = photoFormat; }
    public boolean isNotifyActivity() { return notifyActivity; }
    public void setNotifyActivity(boolean notifyActivity) { this.notifyActivity = notifyActivity; }
    public boolean isNotifyChat() { return notifyChat; }
    public void setNotifyChat(boolean notifyChat) { this.notifyChat = notifyChat; }
    public boolean isNotifyPlans() { return notifyPlans; }
    public void setNotifyPlans(boolean notifyPlans) { this.notifyPlans = notifyPlans; }
    public boolean isNotifyGroupPhoto() { return notifyGroupPhoto; }
    public void setNotifyGroupPhoto(boolean notifyGroupPhoto) { this.notifyGroupPhoto = notifyGroupPhoto; }
}
