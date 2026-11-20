package com.loreapp.loreapp.entity;

import jakarta.persistence.*;

/**
 * How far a member has read a group's chat: the id of the last message they have seen. The messages with a
 * greater id (sent by other people) are the ones that count as unread.
 */
@Entity
@Table(name = "chat_reads",
    uniqueConstraints = @UniqueConstraint(columnNames = {"group_id", "user_id"}))
public class ChatRead {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private LoreGroup group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "last_read_id", nullable = false)
    private long lastReadId;

    public Long getId() { return id; }
    public LoreGroup getGroup() { return group; }
    public void setGroup(LoreGroup group) { this.group = group; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public long getLastReadId() { return lastReadId; }
    public void setLastReadId(long lastReadId) { this.lastReadId = lastReadId; }
}
