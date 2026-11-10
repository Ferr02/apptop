package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.PasswordResetCode;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {
    Optional<PasswordResetCode> findByUser(User user);
}
