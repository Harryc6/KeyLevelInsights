package com.kli.backend.builds;

import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.profiles.BuildObservation;
import com.kli.backend.blizzard.profiles.ObservedItem;
import com.kli.backend.characters.Character;
import com.kli.backend.characters.CharacterRepository;
import com.kli.backend.characters.CharacterSpec;
import com.kli.backend.characters.CharacterSpecRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class CharacterBuildWriterTest {
    @Autowired private CharacterBuildWriter writer;
    @Autowired private CharacterBuildRepository builds;
    @Autowired private CharacterRepository characters;
    @Autowired private CharacterSpecRepository specs;
    @Autowired private TransactionTemplate transactions;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void successiveObservationsCommitToTheSameBuildAndReplaceItsEquipment() {
        var character = characters.save(new Character("Writerfixture", "build-test-" + UUID.randomUUID(), Region.EU));
        try {
            var spec = specs.save(new CharacterSpec(character, 270));
            var observedAt = Instant.parse("2026-12-01T10:00:00Z");
            writer.store(18, new BuildObservation(character.getId(), 270, "first", List.of(
                    new ObservedItem("TRINKET_1", 41), new ObservedItem("TRINKET_2", 42)), observedAt));
            long originalId = builds.findBySeason_IdAndCharacterSpec_Id(18, spec.getId()).orElseThrow().getId();

            var nextScan = observedAt.plusSeconds(21600);
            writer.store(18, new BuildObservation(character.getId(), 270, "second", List.of(new ObservedItem("TRINKET_1", 43)), nextScan));
            transactions.executeWithoutResult(status -> {
                var latest = builds.findBySeason_IdAndCharacterSpec_Id(18, spec.getId()).orElseThrow();
                assertThat(latest.getId()).isEqualTo(originalId);
                assertThat(latest.getLoadoutCode()).isEqualTo("second");
                assertThat(latest.getObservedAt()).isEqualTo(nextScan);
                assertThat(latest.getItemsBySlot()).isEqualTo(Map.of("TRINKET_1", 43));
            });
        } finally {
            transactions.executeWithoutResult(status -> {
                jdbc.update("DELETE FROM character_builds WHERE character_spec_id IN (SELECT id FROM character_specs WHERE character_id = ?)", character.getId());
                jdbc.update("DELETE FROM character_specs WHERE character_id = ?", character.getId());
                characters.deleteById(character.getId());
            });
        }
    }
}
