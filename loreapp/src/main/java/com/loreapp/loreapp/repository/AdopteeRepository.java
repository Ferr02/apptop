package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.Adoptee;
import com.loreapp.loreapp.entity.LoreGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AdopteeRepository extends JpaRepository<Adoptee, Long> {
    List<Adoptee> findByGroup(LoreGroup group);
    long countByGroup(LoreGroup group);
}
