package com.loreapp.loreapp.repository;

import com.loreapp.loreapp.entity.Adoptee;
import com.loreapp.loreapp.entity.AdopteeAction;
import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.LoreGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface AdopteeActionRepository extends JpaRepository<AdopteeAction, Long> {

    /** The points an event gave go away with it. */
    void deleteByEvent(Event event);

    /** Rows of [adoptee id, total points] for every adoptee of the group that has at least one action. */
    @Query("select a.adoptee.id, sum(a.points) from AdopteeAction a where a.adoptee.group = :group group by a.adoptee.id")
    List<Object[]> pointsByAdoptee(@Param("group") LoreGroup group);

    @Query("select coalesce(sum(a.points), 0) from AdopteeAction a where a.adoptee = :adoptee")
    long totalPoints(@Param("adoptee") Adoptee adoptee);
}
