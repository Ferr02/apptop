package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.Nickname;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NicknameRepository extends JpaRepository<Nickname, Long> {
    List<Nickname> findByGroupAndTargetOrderByCreatedAtAsc(LoreGroup group, User target);
    List<Nickname> findByTargetOrderByCreatedAtAsc(User target);
}
