package com.kli.backend.runs;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RunParticipantRepository extends JpaRepository<RunParticipant, Long> {

    @Query("""
        SELECT new com.kli.backend.runs.SpecFrequencyRow(
            r.level, cs.spec, COUNT(rp)
        )
        FROM RunParticipant rp
        JOIN rp.run r
        JOIN rp.characterSpec cs
        WHERE r.period = :period
            AND (CAST(:dungeon AS integer) IS NULL OR r.dungeon = :dungeon)
        GROUP BY r.level, cs.spec
        ORDER BY r.level, cs.spec
        """)
    List<SpecFrequencyRow> findSpecFrequenciesByPeriodAndDungeon(@Param("period") int period, @Param("dungeon") Integer dungeon);


    @Query("""
        SELECT new com.kli.backend.runs.SpecFrequencyRow(
            r.level, cs.spec, COUNT(rp)
        )
        FROM RunParticipant rp
        JOIN rp.run r
        JOIN rp.characterSpec cs
        WHERE r.period = :period
            AND (CAST(:dungeon AS integer) IS NULL OR r.dungeon = :dungeon)
            AND cs.spec IN(:specs)
        GROUP BY r.level, cs.spec
        ORDER BY r.level, cs.spec
        """)
    List<SpecFrequencyRow> findSpecFrequenciesByPeriodAndDungeonAndSpecIn(@Param("period") int period, @Param("dungeon") Integer dungeon, @Param("specs") List<Integer> specs);

    @Query(value = """
        WITH per_run AS (
            SELECT array_agg(cs.spec ORDER BY cs.spec) AS composition,
                r.rating AS rating
            FROM runs r
            JOIN run_participants rp ON rp.run_id = r.id
            JOIN character_specs cs ON cs.id = rp.character_spec_id
            WHERE r.period = :period
              AND r.level = :keyLevel
              AND (CAST(:dungeon AS integer) IS NULL OR r.dungeon = :dungeon)
            GROUP BY r.id, r.rating
        )
        SELECT composition,
            COUNT(*) AS runs,
            AVG(rating),
            CAST(SUM(COUNT(*)) OVER () AS bigint) AS totalRuns,
            COUNT(*) OVER () AS distinctCompositions
        FROM per_run
        GROUP BY composition
        ORDER BY runs DESC, AVG(rating) DESC, composition ASC
        LIMIT 10
        """, nativeQuery = true)
    List<CompositionFrequencyRow> findCompositionFrequenciesByPeriodAndKeyLevelAndDungeon(@Param("period") int period, @Param("keyLevel") int keyLevel, @Param("dungeon") Integer dungeon);

        @Query("""
        SELECT new com.kli.backend.runs.DungeonRating(
            r.dungeon, MAX(r.rating)
        )
        FROM RunParticipant rp
        JOIN rp.run r
        WHERE rp.characterSpec.id = :characterSpecId
            AND r.period IN :periodIds
        GROUP BY r.dungeon
        ORDER BY r.dungeon
        """)
    List<DungeonRating> findDungeonBests(@Param("characterSpecId") long characterSpecId, @Param("periodIds") List<Integer> periodIds);

}
