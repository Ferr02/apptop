package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * One thing a member did with an adoptee. The points are stored with the action, so changing the value of
 * an action type later does not rewrite history. The same table will feed the activity feed and the wrapped.
 */
@Entity
@Table(name = "adoptee_actions")
public class AdopteeAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "adoptee_id", nullable = false)
    private Adoptee adoptee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Set when the points came from an event the adoptee was part of.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private Event event;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AdopteeActionType type;

    @Column(nullable = false)
    private int points;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Adoptee getAdoptee() { return adoptee; }
    public void setAdoptee(Adoptee adoptee) { this.adoptee = adoptee; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Event getEvent() { return event; }
    public void setEvent(Event event) { this.event = event; }
    public AdopteeActionType getType() { return type; }
    public void setType(AdopteeActionType type) { this.type = type; }
    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
