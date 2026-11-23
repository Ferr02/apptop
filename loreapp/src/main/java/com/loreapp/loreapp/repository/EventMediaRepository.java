package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.EventMedia;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface EventMediaRepository extends JpaRepository<EventMedia, Long> {
    List<EventMedia> findByEventOrderByIdAsc(Event event);
    List<EventMedia> findByEventInOrderByIdAsc(Collection<Event> events);
    long countByEvent(Event event);
    boolean existsByEventAndUploadedBy(Event event, User user);
}
