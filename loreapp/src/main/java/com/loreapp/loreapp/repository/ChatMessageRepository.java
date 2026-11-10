package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.ChatMessage;
import com.loreapp.loreapp.entity.LoreGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findTop50ByGroupOrderByIdDesc(LoreGroup group);
    List<ChatMessage> findTop50ByGroupAndIdLessThanOrderByIdDesc(LoreGroup group, Long id);
    List<ChatMessage> findTop200ByGroupAndIdGreaterThanOrderByIdAsc(LoreGroup group, Long id);
}
