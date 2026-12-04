package com.kli.backend.characters;

import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.runs.DungeonRating;
import com.kli.backend.runs.RunParticipantRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class CharacterUpdateServiceTest {
    @Autowired private CharacterUpdateService updater;
    @Autowired private CharacterRepository characters;
    @Autowired private CharacterSpecRepository specs;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private RunParticipantRepository participants;

    // No test transaction: the fixture is committed before the service starts its own transaction.
    @Test
    void rollsBackTheFirstSpecRatingWhenScoringTheSecondSpecFails() {
        var character = characters.save(new Character("Scorefixture", "score-test-" + UUID.randomUUID(), Region.EU));
        try {
            var resto = specs.save(new CharacterSpec(character, 105, 300));
            var feral = specs.save(new CharacterSpec(character, 103, 400));
            var periods = List.of(100, 102);
            var failure = new IllegalStateException("Second score lookup failed");
            when(participants.findDungeonBests(anyLong(), eq(periods)))
                    .thenReturn(List.of(new DungeonRating(249, 310), new DungeonRating(250, 320)))
                    .thenAnswer(invocation -> {
                        // Prove PostgreSQL saw the first update, regardless of which spec was visited first.
                        entityManager.flush();
                        assertEquals(1, jdbc.queryForObject(
                                "SELECT COUNT(*) FROM character_specs WHERE character_id = ? AND rating = 630",
                                Integer.class, character.getId()));
                        throw failure;
                    });

            assertSame(failure, assertThrows(IllegalStateException.class,
                    () -> updater.updateCharacterRating(character.getId(), periods)));
            assertEquals(300.0, specs.findById(resto.getId()).orElseThrow().getRating());
            assertEquals(400.0, specs.findById(feral.getId()).orElseThrow().getRating());
        } finally {
            jdbc.update("DELETE FROM character_specs WHERE character_id = ?", character.getId());
            characters.deleteById(character.getId());
        }
    }
}
