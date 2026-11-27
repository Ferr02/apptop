package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * The heart one member gives to one photo, with its level from 1 to 5 ({@code hearts}). A member has at most one row per
 * photo; taking the heart off deletes the row. The photo's total is the sum of its rows.
 */
@Entity
@Table(name = "photo_hearts",
    uniqueConstraints = @UniqueConstraint(columnNames = {"media_id", "user_id"}))
public class PhotoHeart {

    public static final int MAX_HEARTS = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "media_id", nullable = false)
    private EventMedia media;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private int hearts;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public EventMedia getMedia() { return media; }
    public void setMedia(EventMedia media) { this.media = media; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public int getHearts() { return hearts; }
    public void setHearts(int hearts) { this.hearts = hearts; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
