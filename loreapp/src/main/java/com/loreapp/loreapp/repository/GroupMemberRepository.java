package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.GroupMember;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {
    List<GroupMember> findByGroup(LoreGroup group);
    List<GroupMember> findByUser(User user);
    Optional<GroupMember> findByGroupAndUser(LoreGroup group, User user);
    boolean existsByGroupAndUser(LoreGroup group, User user);
}
