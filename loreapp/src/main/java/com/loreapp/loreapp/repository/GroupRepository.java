package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.LoreGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface GroupRepository extends JpaRepository<LoreGroup, Long> {
    List<LoreGroup> findByNameContainingIgnoreCase(String name);
}
