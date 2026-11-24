package com.loreapp.loreapp.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private LoreGroup group;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "event_date")
    private LocalDate eventDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "event_participants",
        joinColumns = @JoinColumn(name = "event_id"),
        inverseJoinColumns = @JoinColumn(name = "user_id")
    )
    private List<User> participants = new ArrayList<>();

    // Adoptees that took part in the event: each one earned a masterclass for it.
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "event_adoptees",
        joinColumns = @JoinColumn(name = "event_id"),
        inverseJoinColumns = @JoinColumn(name = "adoptee_id")
    )
    private List<Adoptee> adoptees = new ArrayList<>();

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    // The event's song (optional, one per event). Everything comes from the music service, never from the client.
    @Column(name = "music_track_id")
    private Long musicTrackId;

    @Column(name = "music_title", length = 200)
    private String musicTitle;

    @Column(name = "music_artist", length = 200)
    private String musicArtist;

    @Column(name = "music_cover_url", length = 500)
    private String musicCoverUrl;

    @Column(name = "music_preview_url", length = 500)
    private String musicPreviewUrl;

    @Column(name = "music_link", length = 500)
    private String musicLink;

    /** A plan: the event is after today. Its participants are the members who marked themselves. */
    public boolean isFuture() {
        return eventDate != null && eventDate.isAfter(LocalDate.now());
    }

    /**
     * Members can mark or unmark themselves as participants only while the event is a plan (after today): from the day of the
     * event on, the participants stay as they are. (This will change if events get a time of day.)
     */
    public boolean isAttendanceOpen() {
        return isFuture();
    }

    // When the "it is today" reminder and the "upload your photos" one were sent (null = not yet). Only plans get them.
    @Column(name = "first_reminder_at")
    private LocalDateTime firstReminderAt;

    @Column(name = "second_reminder_at")
    private LocalDateTime secondReminderAt;

    public LocalDateTime getFirstReminderAt() { return firstReminderAt; }
    public void setFirstReminderAt(LocalDateTime firstReminderAt) { this.firstReminderAt = firstReminderAt; }
    public LocalDateTime getSecondReminderAt() { return secondReminderAt; }
    public void setSecondReminderAt(LocalDateTime secondReminderAt) { this.secondReminderAt = secondReminderAt; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LoreGroup getGroup() { return group; }
    public void setGroup(LoreGroup group) { this.group = group; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public List<User> getParticipants() { return participants; }
    public void setParticipants(List<User> participants) { this.participants = participants; }
    public List<Adoptee> getAdoptees() { return adoptees; }
    public void setAdoptees(List<Adoptee> adoptees) { this.adoptees = adoptees; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getMusicTrackId() { return musicTrackId; }
    public void setMusicTrackId(Long musicTrackId) { this.musicTrackId = musicTrackId; }
    public String getMusicTitle() { return musicTitle; }
    public void setMusicTitle(String musicTitle) { this.musicTitle = musicTitle; }
    public String getMusicArtist() { return musicArtist; }
    public void setMusicArtist(String musicArtist) { this.musicArtist = musicArtist; }
    public String getMusicCoverUrl() { return musicCoverUrl; }
    public void setMusicCoverUrl(String musicCoverUrl) { this.musicCoverUrl = musicCoverUrl; }
    public String getMusicPreviewUrl() { return musicPreviewUrl; }
    public void setMusicPreviewUrl(String musicPreviewUrl) { this.musicPreviewUrl = musicPreviewUrl; }
    public String getMusicLink() { return musicLink; }
    public void setMusicLink(String musicLink) { this.musicLink = musicLink; }
}
