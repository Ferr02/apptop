package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.LoreGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findByGroupOrderByEventDateAsc(LoreGroup group);
}
