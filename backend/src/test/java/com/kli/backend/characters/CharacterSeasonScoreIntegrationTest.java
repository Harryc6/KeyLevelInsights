package com.kli.backend.characters;

import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.runs.Run;
import com.kli.backend.runs.RunParticipant;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CharacterSeasonScoreIntegrationTest {
    @PersistenceContext private EntityManager em;
    @Autowired private CharacterSpecRepository specs;

    @Test
    void calculatesScoresForOnePageIncludingSpecsWithoutEligibleRuns() {
        var first = new Character("Firstfixture", "page-score-test", Region.EU);
        var second = new Character("Secondfixture", "page-score-test", Region.EU);
        var outsidePage = new Character("Outsidefixture", "page-score-test", Region.EU);
        em.persist(first);
        em.persist(second);
        em.persist(outsidePage);

        var resto = new CharacterSpec(first, 105, 600);
        var feral = new CharacterSpec(first, 103, 400);
        var secondResto = new CharacterSpec(second, 105, 100);
        var outsideResto = new CharacterSpec(outsidePage, 105, 50);
        em.persist(resto);
        em.persist(feral);
        em.persist(secondResto);
        em.persist(outsideResto);

        recordRun(resto, 249, 100, 300);
        recordRun(resto, 249, 102, 310);
        recordRun(resto, 250, 100, 320);
        recordRun(resto, 249, 101, 350);
        recordRun(feral, 250, 101, 400); // Only an out-of-season run: still return this spec, with score zero.
        recordRun(secondResto, 249, 102, 360);
        recordRun(outsideResto, 249, 102, 500);
        em.flush();
        em.clear();

        var rows = specs.findSeasonScoresForCharacters(List.of(first.getId(), second.getId()), List.of(100, 102));

        assertEquals(List.of(
                new CharacterSpecScoreRow(first.getId(), resto.getId(), 600, 630),
                new CharacterSpecScoreRow(first.getId(), feral.getId(), 400, 0),
                new CharacterSpecScoreRow(second.getId(), secondResto.getId(), 100, 360)), rows);
    }

    private void recordRun(CharacterSpec spec, int dungeon, int period, int rating) {
        var run = new Run(dungeon, 18, period, (double) rating, Duration.ofMinutes(30), Region.EU,
                OffsetDateTime.parse("2026-10-19T22:47:49Z"), "season-score-test-" + spec.getId() + "-" + dungeon + "-" + period);
        em.persist(run);
        em.persist(new RunParticipant(run, spec));
    }
}
