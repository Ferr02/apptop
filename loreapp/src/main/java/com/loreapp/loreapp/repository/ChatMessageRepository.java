package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.ChatMessage;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findTop50ByGroupOrderByIdDesc(LoreGroup group);
    List<ChatMessage> findTop50ByGroupAndIdLessThanOrderByIdDesc(LoreGroup group, Long id);
    List<ChatMessage> findTop200ByGroupAndIdGreaterThanOrderByIdAsc(LoreGroup group, Long id);

    /** Messages newer than {@code id} that were written by somebody other than {@code user}. */
    long countByGroupAndIdGreaterThanAndUserNot(LoreGroup group, Long id, User user);

    Optional<ChatMessage> findFirstByGroupOrderByIdDesc(LoreGroup group);
}
