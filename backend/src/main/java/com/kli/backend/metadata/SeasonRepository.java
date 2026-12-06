package com.kli.backend.metadata;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SeasonRepository extends JpaRepository<Season, Integer> {
    @Query("select d.id from Season s join s.dungeons d where s.id = :seasonId order by d.id")
    List<Integer> findDungeonIdsBySeasonId(@Param("seasonId") int seasonId);
}
