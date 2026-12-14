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

import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CharacterSeasonScoreIntegrationTest {
    @PersistenceContext private EntityManager em;
    @Autowired private CharacterSpecRepository specs;
    @Autowired private CharacterUpdateService updater;

    @Test
    void calculatesScoresForOnePageIncludingSpecsWithoutEligibleRuns() {
        var first = new Character("Firstfixture", "page-score-test", Region.EU);
        var second = new Character("Secondfixture", "page-score-test", Region.EU);
        var outsidePage = new Character("Outsidefixture", "page-score-test", Region.EU);
        em.persist(first);
        em.persist(second);
        em.persist(outsidePage);

        var resto = new CharacterSpec(first, 105, new BigDecimal("600"));
        var feral = new CharacterSpec(first, 103, new BigDecimal("400"));
        var secondResto = new CharacterSpec(second, 105, new BigDecimal("100"));
        var outsideResto = new CharacterSpec(outsidePage, 105, new BigDecimal("50"));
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

        assertThat(rows).usingRecursiveComparison()
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(List.of(
                        new CharacterSpecScoreRow(first.getId(), resto.getId(), new BigDecimal("600"), new BigDecimal("630")),
                        new CharacterSpecScoreRow(first.getId(), feral.getId(), new BigDecimal("400"), BigDecimal.ZERO),
                        new CharacterSpecScoreRow(second.getId(), secondResto.getId(), new BigDecimal("100"), new BigDecimal("360"))));
    }

    @Test
    void equivalentFractionalTotalsAcrossDungeonGroupingAndOrderDoNotTriggerUpdates() {
        var first = new Character("Decimalfirst", "decimal-season-score-test", Region.EU);
        var second = new Character("Decimalsecond", "decimal-season-score-test", Region.EU);
        em.persist(first);
        em.persist(second);
        var expected = new BigDecimal("300.423456789012345678901");
        var firstSpec = new CharacterSpec(first, 105, expected);
        var secondSpec = new CharacterSpec(second, 105, new BigDecimal("300.42345678901234567890100"));
        em.persist(firstSpec);
        em.persist(secondSpec);

        recordRun(firstSpec, 249, 102, new BigDecimal("0.1"));
        recordRun(firstSpec, 250, 102, new BigDecimal("0.2"));
        recordRun(firstSpec, 251, 102, new BigDecimal("300.123456789012345678901"));
        recordRun(secondSpec, 251, 102, new BigDecimal("0.423456789012345678901"));
        recordRun(secondSpec, 249, 102, new BigDecimal("300"));
        em.flush();
        em.clear();
        var page = List.of(second.getId(), first.getId());
        var periods = List.of(102);

        assertThat(specs.findSeasonScoresForCharacters(page, periods))
                .extracting(CharacterSpecScoreRow::calculatedRating)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(expected, expected);
        var changes = updater.updateCharacterSpecs(page, periods);
        assertThat(changes.specsChanged()).isZero();
        assertThat(changes.ratingDelta()).isZero();
        em.flush();
        em.clear();
        assertThat(specs.findById(firstSpec.getId()).orElseThrow().getRating()).isEqualByComparingTo(expected);
        assertThat(specs.findById(secondSpec.getId()).orElseThrow().getRating()).isEqualByComparingTo(expected);
        assertThat(updater.updateCharacterSpecs(page, periods).specsChanged()).isZero();
    }

    @Test
    void singleRegionRefreshRanksOnlyCharactersInTheRequestedRegion() {
        int specId = -270;
        var eu = persistScore("EuMonk", Region.EU, specId, "4200");
        persistScore("UsMonk", Region.US, specId, "4500");
        em.flush();
        em.clear();

        var rows = specs.findTopOnePercentBySpec(specId, List.of("eu"));

        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.characterId()).isEqualTo(eu.getId());
            assertThat(row.region()).isEqualTo("eu");
        });
    }

    @Test
    void topOnePercentPoolsEnabledRegionsAndIncludesEveryTieAtTheCutoff() {
        // Stand-in for Resto so existing live spec scores in the test DB cannot change the denominator.
        int specId = -105;
        var first = persistScore("Leader", Region.EU, specId, "4400");
        var euTie = persistScore("EuTie", Region.EU, specId, "4350.12345");
        var twTie = persistScore("TwTie", Region.TW, specId, "4350.123450");
        persistScore("JustBelow", Region.TW, specId, "4350.12344999999999999");
        for (int i = 0; i < 97; i++) {
            persistScore("Member" + i, i % 2 == 0 ? Region.EU : Region.TW, specId, "4000");
        }
        persistScore("Unscored", Region.EU, specId, "0");
        persistScore("DisabledRegion", Region.US, specId, "5000");
        em.persist(new CharacterSpec(first, 103, new BigDecimal("6000")));
        em.flush();
        em.clear();

        var regions = List.of("eu", "tw");
        var rows = specs.findTopOnePercentBySpec(specId, regions);

        assertThat(rows).usingRecursiveComparison()
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(List.of(
                        new RankedSpecEntry(first.getId(), "Leader", "cohort-test", "eu", new BigDecimal("4400"), 1, 101),
                        new RankedSpecEntry(euTie.getId(), "EuTie", "cohort-test", "eu", new BigDecimal("4350.12345"), 2, 101),
                        new RankedSpecEntry(twTie.getId(), "TwTie", "cohort-test", "tw", new BigDecimal("4350.12345"), 2, 101)));

        // Partition only after ranking: each row must retain its global rank and population.
        for (int partition = 0; partition < 4; partition++) {
            int bucket = partition;
            var expected = rows.stream().filter(row -> row.characterId() % 4 == bucket).toList();
            assertThat(specs.findTopOnePercentBySpec(specId, regions, 4, bucket))
                    .as("partition %d", bucket)
                    .containsExactlyElementsOf(expected);
        }
    }

    private Character persistScore(String name, Region region, int specId, String score) {
        var character = new Character(name, "cohort-test", region);
        em.persist(character);
        em.persist(new CharacterSpec(character, specId, new BigDecimal(score)));
        return character;
    }

    private void recordRun(CharacterSpec spec, int dungeon, int period, int rating) {
        recordRun(spec, dungeon, period, BigDecimal.valueOf(rating));
    }

    private void recordRun(CharacterSpec spec, int dungeon, int period, BigDecimal rating) {
        var run = new Run(dungeon, 18, period, rating, Duration.ofMinutes(30), Region.EU,
                OffsetDateTime.parse("2026-10-19T22:47:49Z"), "season-score-test-" + spec.getId() + "-" + dungeon + "-" + period);
        em.persist(run);
        em.persist(new RunParticipant(run, spec));
    }
}
