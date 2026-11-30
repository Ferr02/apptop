package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.EventMedia;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.entity.LoreGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface EventMediaRepository extends JpaRepository<EventMedia, Long> {
    List<EventMedia> findByEventOrderByIdAsc(Event event);
    List<EventMedia> findByEventInOrderByIdAsc(Collection<Event> events);
    long countByEvent(Event event);
    /** The group's photos marked as "everybody appears" taken at events of the period (from included, to excluded), newest first. */
    @Query("select m from EventMedia m where m.groupPhoto = true and m.event.group = :g "
        + "and m.event.eventDate >= :from and m.event.eventDate < :to order by m.id desc")
    List<EventMedia> groupPhotos(@Param("g") LoreGroup g, @Param("from") LocalDate from, @Param("to") LocalDate to);

    boolean existsByEventAndUploadedBy(Event event, User user);
}
