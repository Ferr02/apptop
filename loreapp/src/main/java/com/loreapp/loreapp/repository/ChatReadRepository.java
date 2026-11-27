package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.ChatRead;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ChatReadRepository extends JpaRepository<ChatRead, Long> {
    Optional<ChatRead> findByGroupAndUser(LoreGroup group, User user);
    void deleteByUser(User user);
}
