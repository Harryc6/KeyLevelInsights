package com.kli.backend.characters;

import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.runs.Run;
import com.kli.backend.runs.RunParticipant;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@ActiveProfiles("test")
class CharacterPageScoreIntegrationTest {
    @Autowired private CharacterUpdateService updater;
    @Autowired private EntityManager em;
    @Autowired private TransactionTemplate transactions;
    @Autowired private JdbcTemplate jdbc;
    @MockitoSpyBean private CharacterSpecRepository specs;

    private final List<Integer> periods = List.of(100, 102);
    private List<Long> page;
    private long firstSpecId, offSpecId, secondSpecId, runId;

    // Commit the fixture separately so every call to the service owns its page transaction.
    @BeforeEach
    void createPage() {
        transactions.executeWithoutResult(status -> {
            String key = "page-write-" + UUID.randomUUID();
            var first = new Character("First", key, Region.EU);
            var second = new Character("Second", key, Region.EU);
            em.persist(first);
            em.persist(second);
            var firstSpec = new CharacterSpec(first, 105, new BigDecimal("300"));
            var offSpec = new CharacterSpec(first, 103, new BigDecimal("135"));
            var secondSpec = new CharacterSpec(second, 105, new BigDecimal("400"));
            em.persist(firstSpec);
            em.persist(offSpec);
            em.persist(secondSpec);
            var run = new Run(249, 18, 102, new BigDecimal("310"), Duration.ofMinutes(30), Region.EU,
                    OffsetDateTime.parse("2026-10-19T22:47:49Z"), key);
            em.persist(run);
            em.persist(new RunParticipant(run, firstSpec));
            em.persist(new RunParticipant(run, secondSpec));
            page = List.of(first.getId(), second.getId());
            firstSpecId = firstSpec.getId();
            offSpecId = offSpec.getId();
            secondSpecId = secondSpec.getId();
            runId = run.getId();
        });
    }

    @AfterEach
    void removePage() {
        if (page == null) return;
        transactions.executeWithoutResult(status -> {
            jdbc.update("DELETE FROM run_participants WHERE run_id = ?", runId);
            jdbc.update("DELETE FROM runs WHERE id = ?", runId);
            jdbc.update("DELETE FROM character_specs WHERE character_id IN (?, ?)", page.get(0), page.get(1));
            jdbc.update("DELETE FROM characters WHERE id IN (?, ?)", page.get(0), page.get(1));
        });
    }

    @Test
    void commitsScoresForBothCharactersAndReportsNoChangesOnReplay() {
        // +10 for the first main spec, -135 for the off-spec without a run, -90 for the second main spec.
        assertChanges(3, "-215", updater.updateCharacterSpecs(page, periods));
        assertRatings(310, 0, 310);

        assertChanges(0, "0", updater.updateCharacterSpecs(page, periods));
        assertRatings(310, 0, 310);
    }

    @Test
    void rollsBackTheWholePageWhenWritingTheSecondCharacterFails() {
        var failure = new RuntimeException("Second character write failed");
        doAnswer(invocation -> {
            em.flush();
            // Same transaction: JDBC can see the first character's writes before the failure.
            assertRatings(310, 0, 400);
            throw failure;
        }).when(specs).getReferenceById(secondSpecId);

        assertSame(failure, assertThrows(RuntimeException.class, () -> updater.updateCharacterSpecs(page, periods)));
        // Outside the failed transaction: even the flushed writes must have been undone.
        assertRatings(300, 135, 400);
    }

    private void assertRatings(long first, long off, long second) {
        assertThat(jdbc.queryForList(
                "SELECT rating FROM character_specs WHERE id IN (?, ?, ?) ORDER BY id",
                BigDecimal.class, firstSpecId, offSpecId, secondSpecId))
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(BigDecimal.valueOf(first), BigDecimal.valueOf(off), BigDecimal.valueOf(second));
    }

    private void assertChanges(int changed, String delta, RatingUpdateResults result) {
        assertEquals(changed, result.specsChanged());
        assertThat(result.ratingDelta()).isEqualByComparingTo(delta);
    }
}
