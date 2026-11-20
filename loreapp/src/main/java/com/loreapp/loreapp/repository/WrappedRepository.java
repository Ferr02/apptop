package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.LoreGroup;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Counting queries for the yearly wrapped. Every one returns rows of [key id, amount] for one group inside
 * a range ({@code from} included, {@code to} excluded). Events are placed by the date they happened; all the
 * rest by the moment it was done.
 */
public interface WrappedRepository extends Repository<Event, Long> {

    @Query("select e.eventDate from Event e where e.group = :g and e.eventDate >= :from and e.eventDate < :to")
    List<LocalDate> eventDates(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    // ----- Figures per event and per photo, to pick the most relevant ones (see EventRanking). Events are placed by their date.

    @Query("select e from Event e where e.group = :g and e.eventDate >= :from and e.eventDate < :to")
    List<Event> eventsOfYear(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select e.id, count(u) from Event e join e.participants u "
        + "where e.group = :g and e.eventDate >= :from and e.eventDate < :to group by e.id")
    List<Object[]> participantsPerEvent(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select e.id, count(a) from Event e join e.adoptees a "
        + "where e.group = :g and e.eventDate >= :from and e.eventDate < :to group by e.id")
    List<Object[]> adopteesPerEvent(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** [event id, different people who uploaded a photo]. */
    @Query("select m.event.id, count(distinct m.uploadedBy.id) from EventMedia m "
        + "where m.event.group = :g and m.event.eventDate >= :from and m.event.eventDate < :to group by m.event.id")
    List<Object[]> contributorsPerEvent(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** [event id, comments (on the event and on its photos), different people who commented]. */
    @Query("select c.event.id, count(c), count(distinct c.user.id) from Comment c "
        + "where c.event.group = :g and c.event.eventDate >= :from and c.event.eventDate < :to group by c.event.id")
    List<Object[]> conversationPerEvent(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** [photo id, hearts]. */
    @Query("select h.media.id, sum(h.hearts) from PhotoHeart h "
        + "where h.media.event.group = :g and h.media.event.eventDate >= :from and h.media.event.eventDate < :to group by h.media.id")
    List<Object[]> heartsPerPhoto(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** [photo id, comments, different people who commented]. */
    @Query("select c.media.id, count(c), count(distinct c.user.id) from Comment c "
        + "where c.media is not null and c.event.group = :g and c.event.eventDate >= :from and c.event.eventDate < :to "
        + "group by c.media.id")
    List<Object[]> conversationPerPhoto(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** The year's events that have a song, oldest first (their songs are the slideshow's soundtrack). */
    @Query("select e from Event e where e.group = :g and e.eventDate >= :from and e.eventDate < :to "
        + "and e.musicPreviewUrl is not null order by e.eventDate asc, e.id asc")
    List<Event> eventsWithMusic(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select u.id, count(e) from Event e join e.participants u "
        + "where e.group = :g and e.eventDate >= :from and e.eventDate < :to group by u.id")
    List<Object[]> eventsPerParticipant(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select a.id, count(e) from Event e join e.adoptees a "
        + "where e.group = :g and e.eventDate >= :from and e.eventDate < :to group by a.id")
    List<Object[]> eventsPerAdoptee(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select m.uploadedBy.id, count(m) from EventMedia m "
        + "where m.event.group = :g and m.createdAt >= :from and m.createdAt < :to group by m.uploadedBy.id")
    List<Object[]> photosPerUploader(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select c.user.id, count(c) from Comment c "
        + "where c.event.group = :g and c.createdAt >= :from and c.createdAt < :to group by c.user.id")
    List<Object[]> commentsPerUser(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select c.media.id, count(c) from Comment c "
        + "where c.media is not null and c.event.group = :g and c.createdAt >= :from and c.createdAt < :to group by c.media.id")
    List<Object[]> commentsPerPhoto(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select x.user.id, count(x) from AdopteeAction x "
        + "where x.adoptee.group = :g and x.createdAt >= :from and x.createdAt < :to group by x.user.id")
    List<Object[]> actionsPerUser(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select x.adoptee.id, sum(x.points) from AdopteeAction x "
        + "where x.adoptee.group = :g and x.createdAt >= :from and x.createdAt < :to group by x.adoptee.id")
    List<Object[]> pointsPerAdoptee(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select n.target.id, count(n) from Nickname n "
        + "where n.group = :g and n.createdAt >= :from and n.createdAt < :to group by n.target.id")
    List<Object[]> nicknamesReceived(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
