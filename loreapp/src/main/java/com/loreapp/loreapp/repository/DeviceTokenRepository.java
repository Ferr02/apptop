package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.DeviceToken;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {
    Optional<DeviceToken> findByToken(String token);
    List<DeviceToken> findByUserIn(Collection<User> users);

    @Transactional
    void deleteByToken(String token);

    @Transactional
    void deleteByUser(User user);
}
