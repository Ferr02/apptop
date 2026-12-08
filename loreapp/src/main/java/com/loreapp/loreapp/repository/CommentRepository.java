package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.Comment;
import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.EventMedia;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByEventAndMediaIsNullOrderByCreatedAtAsc(Event event);
    List<Comment> findByMediaOrderByCreatedAtAsc(EventMedia media);
    /** Every comment of these events, the events' own (no photo) and their photos', in one query: the Wrapped reads them. */
    List<Comment> findByEventIn(Collection<Event> events);

    long countByMedia(EventMedia media);
    void deleteByMedia(EventMedia media);
    void deleteByEvent(Event event);
}
