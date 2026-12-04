package com.kli.backend.characters;

import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.runs.DungeonRating;
import com.kli.backend.runs.Run;
import com.kli.backend.runs.RunParticipant;
import com.kli.backend.runs.RunParticipantRepository;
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
    @Autowired private RunParticipantRepository participants;
    @Autowired private CharacterUpdateService updater;

    @Test
    void sumsEachSpecsBestRunPerDungeonOnlyInExplicitSeasonPeriods() {
        var druid = new Character("Druidfixture", "season-score-test", Region.EU);
        var other = new Character("Otherfixture", "season-score-test", Region.EU);
        em.persist(druid);
        em.persist(other);
        var resto = new CharacterSpec(druid, 105);
        var feral = new CharacterSpec(druid, 103);
        var otherResto = new CharacterSpec(other, 105);
        em.persist(resto);
        em.persist(feral);
        em.persist(otherResto);

        recordRun(resto, 249, 100, 300);
        recordRun(resto, 249, 102, 310);
        recordRun(resto, 250, 100, 320);
        recordRun(resto, 249, 101, 350); // Between the bounds, but not a member of this season.
        recordRun(feral, 249, 102, 340);
        recordRun(otherResto, 250, 102, 360);
        em.flush();
        em.clear();

        var periods = List.of(100, 102);
        assertEquals(List.of(new DungeonRating(249, 310), new DungeonRating(250, 320)),
                participants.findDungeonBests(resto.getId(), periods));

        updater.updateCharacterRating(druid.getId(), periods);
        em.flush();
        em.clear();
        assertEquals(630.0, em.find(CharacterSpec.class, resto.getId()).getRating());
        assertEquals(340.0, em.find(CharacterSpec.class, feral.getId()).getRating());
    }

    private void recordRun(CharacterSpec spec, int dungeon, int period, int rating) {
        var run = new Run(dungeon, 18, period, (double) rating, Duration.ofMinutes(30), Region.EU,
                OffsetDateTime.parse("2026-10-19T22:47:49Z"), "season-score-test-" + spec.getId() + "-" + dungeon + "-" + period);
        em.persist(run);
        em.persist(new RunParticipant(run, spec));
    }
}
