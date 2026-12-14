package com.kli.backend.characters;

import com.kli.backend.blizzard.enums.Region;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CharacterSpecRepository extends JpaRepository<CharacterSpec, Long> {

    List<CharacterSpec> getByCharacterId(Long characterId);

    Optional<CharacterSpec> findByCharacter_IdAndSpec(long characterId, int spec);

    // Pass one page of characters from the same region and that region's verified season periods.
    @Query(value = """
        WITH page_specs AS (
            SELECT id, character_id, rating
            FROM character_specs
            WHERE character_id IN (:characterIds)
        ),
        dungeon_bests AS (
            SELECT ps.id AS character_spec_id, r.dungeon, MAX(r.rating) AS best_rating
            FROM page_specs ps
            JOIN run_participants rp ON rp.character_spec_id = ps.id
            JOIN runs r ON r.id = rp.run_id
            WHERE r.period IN (:periodIds)
            GROUP BY ps.id, r.dungeon
        ),
        season_scores AS (
            SELECT character_spec_id, SUM(best_rating) AS calculated_rating
            FROM dungeon_bests
            GROUP BY character_spec_id
        )
        SELECT ps.character_id, ps.id, ps.rating, COALESCE(s.calculated_rating, 0.0) AS calculated_rating
        FROM page_specs ps
        LEFT JOIN season_scores s ON s.character_spec_id = ps.id
        ORDER BY ps.character_id, ps.id
        """, nativeQuery = true)
    List<CharacterSpecScoreRow> findSeasonScoresForCharacters(@Param("characterIds") List<Long> characterIds, @Param("periodIds") List<Integer> periodIds);

    List<CharacterSpec> findAllByCharacterIn(Collection<Character> characters);

    default List<RankedSpecEntry> findTopOnePercentBySpec(int specId, Collection<String> regions) {
        return findTopOnePercentBySpec(specId, regions, 1, 0);
    }

    @Query(value = """
    WITH ranked AS (
        SELECT cs.character_id,
               c.name,
               c.realm,
               c.region,
               cs.rating,
               RANK() OVER (ORDER BY cs.rating DESC) AS score_rank,
               COUNT(*) OVER () AS eligible_population
        FROM character_specs cs
        JOIN characters c ON c.id = cs.character_id
        WHERE cs.spec = :specId
          AND cs.rating > 0
          AND c.region IN (:regions)
    )
    SELECT character_id, name, realm, region, rating,
           score_rank, eligible_population
    FROM ranked
    WHERE score_rank <= CEIL(eligible_population * 0.01)
        AND MOD(character_id, :partitionCount) = :partition
    ORDER BY score_rank, character_id
    """, nativeQuery = true)
    List<RankedSpecEntry> findTopOnePercentBySpec(@Param("specId") int specId, @Param("regions") Collection<String> regions, @Param("partitionCount") int partitionCount, @Param("partition") int partition);


}
