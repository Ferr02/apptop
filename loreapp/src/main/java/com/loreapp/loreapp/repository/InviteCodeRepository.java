package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.InviteCode;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface InviteCodeRepository extends JpaRepository<InviteCode, Long> {
    Optional<InviteCode> findByCode(String code);
    List<InviteCode> findTop30ByOrderByCreatedAtDesc();

    /** Marks the code as used only if nobody has taken it meanwhile: returns 1, or 0 if it is gone. */
    @Modifying
    @Query("update InviteCode c set c.usedBy = :user, c.usedAt = :now "
        + "where c.id = :id and c.usedBy is null and c.revoked = false")
    int claim(@Param("id") Long id, @Param("user") User user, @Param("now") LocalDateTime now);
}
