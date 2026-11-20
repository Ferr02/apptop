package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.EventMedia;
import com.loreapp.loreapp.entity.PhotoHeart;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PhotoHeartRepository extends JpaRepository<PhotoHeart, Long> {

    Optional<PhotoHeart> findByMediaAndUser(EventMedia media, User user);

    /** Every row for these photos, to total them (and find the viewer's own) in one query. */
    List<PhotoHeart> findByMediaIn(Collection<EventMedia> media);

    void deleteByMedia(EventMedia media);

    @Query("select coalesce(sum(h.hearts), 0) from PhotoHeart h where h.media = :media")
    long totalOfPhoto(@Param("media") EventMedia media);

    @Query("select coalesce(sum(h.hearts), 0) from PhotoHeart h where h.media.event = :event")
    long totalOfEvent(@Param("event") Event event);

    /** Rows of [event id, total hearts] for the events that have any. */
    @Query("select h.media.event.id, sum(h.hearts) from PhotoHeart h where h.media.event in :events group by h.media.event.id")
    List<Object[]> totalsByEvent(@Param("events") Collection<Event> events);
}
