package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * The hearts one member gives to one photo: one or two. A member has at most one row per photo; taking the hearts back
 * deletes the row. The photo's total is the sum of its rows.
 */
@Entity
@Table(name = "photo_hearts",
    uniqueConstraints = @UniqueConstraint(columnNames = {"media_id", "user_id"}))
public class PhotoHeart {

    public static final int MAX_HEARTS = 2;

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
