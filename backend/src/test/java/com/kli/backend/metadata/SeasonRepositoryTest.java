package com.kli.backend.metadata;

import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SeasonRepositoryTest {
    @Autowired private SeasonRepository seasons;
    @Autowired private EntityManager em;

    @Test
    void removingAReturningDungeonOnlyChangesTheSelectedSeason() {
        var first = new Season(-101, "First season");
        var next = new Season(-102, "Next season");
        var returning = new Dungeon(-201, "Returning dungeon");
        var other = new Dungeon(-202, "Other dungeon");
        em.persist(returning);
        em.persist(other);
        first.getDungeons().add(returning);
        next.getDungeons().add(returning);
        next.getDungeons().add(other);
        em.persist(first);
        em.persist(next);
        em.flush();
        em.clear();

        assertEquals(List.of(other.getId(), returning.getId()), seasons.findDungeonIdsBySeasonId(next.getId()));
        seasons.findById(next.getId()).orElseThrow().getDungeons().remove(returning);
        em.flush();
        em.clear();

        assertEquals(List.of(other.getId()), seasons.findDungeonIdsBySeasonId(next.getId()));
        assertEquals(List.of(returning.getId()), seasons.findDungeonIdsBySeasonId(first.getId()));
        assertEquals("Returning dungeon", em.find(Dungeon.class, returning.getId()).getName());
    }
}
