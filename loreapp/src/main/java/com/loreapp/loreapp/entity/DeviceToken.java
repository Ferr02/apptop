package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * A phone that can receive push notifications for a user. The token is what Firebase uses to find the phone.
 * One user can have several phones, and a token belongs to one user at a time (if somebody else logs in on the
 * same phone, the token passes to them).
 */
@Entity
@Table(name = "device_tokens", indexes = @Index(name = "idx_device_user", columnList = "user_id"))
public class DeviceToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true, length = 500)
    private String token;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
