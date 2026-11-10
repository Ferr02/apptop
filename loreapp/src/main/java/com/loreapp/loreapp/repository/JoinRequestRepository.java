package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.JoinRequest;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface JoinRequestRepository extends JpaRepository<JoinRequest, Long> {
    List<JoinRequest> findByGroupOrderByCreatedAtAsc(LoreGroup group);
    List<JoinRequest> findByUser(User user);
    Optional<JoinRequest> findByGroupAndUser(LoreGroup group, User user);
}
