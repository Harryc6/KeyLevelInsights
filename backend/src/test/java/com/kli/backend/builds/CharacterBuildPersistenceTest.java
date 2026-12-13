package com.kli.backend.builds;

import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.characters.Character;
import com.kli.backend.characters.CharacterSpec;
import com.kli.backend.metadata.Season;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CharacterBuildPersistenceTest {
    @PersistenceContext private EntityManager em;

    @Test
    void replacementDropsStaleSlotsWithoutAffectingThePriorSeason() {
        var previousSeason = new Season(-301, "Previous fixture season");
        var season = new Season(-302, "Current fixture season");
        var character = new Character("Buildfixture", "build-fixture", Region.EU);
        var spec = new CharacterSpec(character, 270);
        em.persist(previousSeason);
        em.persist(season);
        em.persist(character);
        em.persist(spec);

        var firstScan = Instant.parse("2026-12-01T10:00:00Z");
        var laterScan = Instant.parse("2026-12-01T16:00:00Z");
        var previous = new CharacterBuild(previousSeason, spec, "old-season", firstScan, Map.of("HEAD", 31));
        var originalGear = Map.of("TRINKET_1", 41, "TRINKET_2", 42, "FINGER_1", 50, "FINGER_2", 50);
        var current = new CharacterBuild(season, spec, "first-loadout", firstScan, originalGear);
        em.persist(previous);
        em.persist(current);
        em.flush();
        em.clear();

        var stored = em.find(CharacterBuild.class, current.getId());
        assertThat(stored.getItemsBySlot()).isEqualTo(originalGear);
        var replacement = Map.of("TRINKET_1", 43, "FINGER_1", 50, "FINGER_2", 50);
        stored.replaceObservation("new-loadout", laterScan, replacement);
        em.flush();
        em.clear();

        var latest = em.createQuery("from CharacterBuild b where b.season.id = :season and b.characterSpec.id = :spec", CharacterBuild.class)
                .setParameter("season", season.getId()).setParameter("spec", spec.getId()).getSingleResult();
        assertThat(latest.getId()).isEqualTo(current.getId());
        assertThat(latest.getLoadoutCode()).isEqualTo("new-loadout");
        assertThat(latest.getObservedAt()).isEqualTo(laterScan);
        assertThat(latest.getItemsBySlot()).isEqualTo(replacement);
        assertThat(em.find(CharacterBuild.class, previous.getId()).getItemsBySlot()).containsExactlyEntriesOf(Map.of("HEAD", 31));
    }
}
