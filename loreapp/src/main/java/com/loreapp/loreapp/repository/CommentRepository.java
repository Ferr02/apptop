package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.Comment;
import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.EventMedia;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByEventAndMediaIsNullOrderByCreatedAtAsc(Event event);
    List<Comment> findByMediaOrderByCreatedAtAsc(EventMedia media);
    long countByMedia(EventMedia media);
    void deleteByMedia(EventMedia media);
}
