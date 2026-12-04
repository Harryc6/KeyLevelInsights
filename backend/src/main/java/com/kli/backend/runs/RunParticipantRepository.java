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
        GROUP BY r.level, cs.spec
        ORDER BY r.level, cs.spec
        """)
    List<SpecFrequencyRow> findSpecFrequenciesByPeriod(@Param("period") int period);

    @Query("""
        SELECT new com.kli.backend.runs.SpecFrequencyRow(
            r.level, cs.spec, COUNT(rp)
        )
        FROM RunParticipant rp
        JOIN rp.run r
        JOIN rp.characterSpec cs
        WHERE r.period = :period AND r.dungeon = :dungeon
        GROUP BY r.level, cs.spec
        ORDER BY r.level, cs.spec
        """)
    List<SpecFrequencyRow> findSpecFrequenciesByPeriodAndDungeon(@Param("period") int period, @Param("dungeon") int dungeon);

    @Query("""
        SELECT new com.kli.backend.runs.SpecFrequencyRow(
            r.level, cs.spec, COUNT(rp)
        )
        FROM RunParticipant rp
        JOIN rp.run r
        JOIN rp.characterSpec cs
        WHERE r.period = :period AND cs.spec IN(:specs)
        GROUP BY r.level, cs.spec
        ORDER BY r.level, cs.spec
        """)
    List<SpecFrequencyRow> findSpecFrequenciesByPeriodAndSpecIn(@Param("period") int period, @Param("specs") List<Integer> specs);

    @Query("""
        SELECT new com.kli.backend.runs.SpecFrequencyRow(
            r.level, cs.spec, COUNT(rp)
        )
        FROM RunParticipant rp
        JOIN rp.run r
        JOIN rp.characterSpec cs
        WHERE r.period = :period AND r.dungeon = :dungeon AND cs.spec IN(:specs)
        GROUP BY r.level, cs.spec
        ORDER BY r.level, cs.spec
        """)
    List<SpecFrequencyRow> findSpecFrequenciesByPeriodAndDungeonAndSpecIn(@Param("period") int period, @Param("dungeon") int dungeon, @Param("specs") List<Integer> specs);

    @Query(value = """
        WITH per_run AS (
            SELECT array_agg(cs.spec ORDER BY cs.spec) AS composition,
                r.rating AS rating
            FROM runs r
            JOIN run_participants rp ON rp.run_id = r.id
            JOIN character_specs cs ON cs.id = rp.character_spec_id
            WHERE r.period = :period
              AND r.level = :keyLevel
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
    List<CompositionFrequencyRow> findCompositionFrequenciesByPeriodAndKeyLevel(@Param("period") int period, @Param("keyLevel") int keyLevel);

}
