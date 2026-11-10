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

    @Query("select m.user.id, count(m) from ChatMessage m "
        + "where m.group = :g and m.createdAt >= :from and m.createdAt < :to group by m.user.id")
    List<Object[]> messagesPerUser(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select a.adoptedBy.id, count(a) from Adoptee a "
        + "where a.group = :g and a.createdAt >= :from and a.createdAt < :to group by a.adoptedBy.id")
    List<Object[]> adoptionsPerUser(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select x.user.id, count(x) from AdopteeAction x "
        + "where x.adoptee.group = :g and x.createdAt >= :from and x.createdAt < :to group by x.user.id")
    List<Object[]> actionsPerUser(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select x.adoptee.id, sum(x.points) from AdopteeAction x "
        + "where x.adoptee.group = :g and x.createdAt >= :from and x.createdAt < :to group by x.adoptee.id")
    List<Object[]> pointsPerAdoptee(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select n.target.id, count(n) from Nickname n "
        + "where n.group = :g and n.createdAt >= :from and n.createdAt < :to group by n.target.id")
    List<Object[]> nicknamesReceived(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select n.author.id, count(n) from Nickname n "
        + "where n.group = :g and n.createdAt >= :from and n.createdAt < :to group by n.author.id")
    List<Object[]> nicknamesGiven(@Param("g") LoreGroup g, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
