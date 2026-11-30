package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.LoreGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findByGroupOrderByEventDateAsc(LoreGroup group);

    /** The events of a group from this day on (plans and today's): where somebody who leaves the group is unmarked. */
    List<Event> findByGroupAndEventDateGreaterThanEqual(LoreGroup group, LocalDate from);

    /** Events of this day that have not had their first reminder yet. */
    List<Event> findByEventDateAndFirstReminderAtIsNull(LocalDate date);

    /** Events from this day on that had the first reminder but not the second one yet. */
    List<Event> findByEventDateGreaterThanEqualAndFirstReminderAtIsNotNullAndSecondReminderAtIsNull(LocalDate from);
}
