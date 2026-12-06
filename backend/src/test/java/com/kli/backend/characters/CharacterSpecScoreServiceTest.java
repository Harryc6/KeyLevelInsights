package com.kli.backend.characters;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.kli.backend.blizzard.DungeonCollectionProperties;
import com.kli.backend.blizzard.dto.BlizzardHref;
import com.kli.backend.blizzard.dto.BlizzardIdReference;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.seasons.SeasonClient;
import com.kli.backend.blizzard.seasons.dto.SeasonDetails;
import com.kli.backend.blizzard.seasons.dto.SeasonIndex;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.math.MathContext;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@SpringBootTest
@ActiveProfiles("test")
class CharacterSpecScoreServiceTest {
    @Autowired private CharacterRepository characters;
    @Autowired private CharacterSpecRepository specs;
    @Autowired private CharacterUpdateService updater;

    @Test
    void reportsZeroChangedSpecsAndZeroNetDeltaOnIdenticalRerun() {
        // The regional worker uses its own thread/transaction; give it one committed character, not the whole DB.
        var character = characters.save(new Character("Replayfixture", "score-replay-" + UUID.randomUUID(), Region.EU));
        var logger = (Logger) LoggerFactory.getLogger(CharacterSpecScoreService.class);
        var events = new ListAppender<ILoggingEvent>();
        try {
            // No runs in the new season: the old score should fall to zero exactly once.
            var spec = specs.save(new CharacterSpec(character, 105, new BigDecimal("300")));
            var pageSource = mock(CharacterRepository.class);
            when(pageSource.findAllByRegion(eq(Region.EU), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(character)));
            var seasons = mock(SeasonClient.class);
            var season = new BlizzardIdReference(new BlizzardHref(URI.create("https://example.test/season/18")), 18);
            when(seasons.fetchSeasonIndex(Region.EU)).thenReturn(new SeasonIndex(null, List.of(season), season));
            when(seasons.fetchSeason(season.key().href())).thenReturn(new SeasonDetails(null, 18, null, null,
                    List.of(new BlizzardIdReference(null, 102)), "Fixture season"));
            var service = new CharacterSpecScoreService(pageSource, seasons, updater,
                    new DungeonCollectionProperties(Set.of(Region.EU)));

            events.start();
            logger.addAppender(events);
            service.updateAllSpecRatings();
            assertThat(specs.findById(spec.getId()).orElseThrow().getRating()).isZero();
            service.updateAllSpecRatings();

            assertThat(events.list.stream().map(ILoggingEvent::getFormattedMessage)
                    .filter(line -> line.contains("specUpdates=")))
                    .satisfiesExactly(first -> assertThat(first).contains("region=eu").containsPattern("specUpdates=1 totalDelta=-300(?:\\.0+)? "),
                            replay -> assertThat(replay).contains("region=eu").containsPattern("specUpdates=0 totalDelta=0(?:\\.0+)? "));
        } finally {
            logger.detachAppender(events);
            events.stop();
            specs.deleteAll(specs.getByCharacterId(character.getId()));
            characters.deleteById(character.getId());
        }
    }

    @Test
    void ignoresScaleDifferencesButPersistsEveryNonzeroFractionalChange() {
        var repository = mock(CharacterSpecRepository.class);
        var spec = new CharacterSpec();
        var ids = List.of(1L);
        var periods = List.of(102);
        when(repository.findSeasonScoresForCharacters(ids, periods)).thenReturn(List.of(
                new CharacterSpecScoreRow(1, 11, new BigDecimal("0.30"), new BigDecimal("0.3000")),
                new CharacterSpecScoreRow(1, 12, new BigDecimal("300.12345678901234567890"),
                        new BigDecimal("300.12345678901234567891"))));
        when(repository.getReferenceById(12L)).thenReturn(spec);

        var result = new CharacterUpdateService(repository).updateCharacterSpecs(ids, periods);

        assertThat(result.specsChanged()).isEqualTo(1);
        assertThat(result.ratingDelta()).isEqualByComparingTo("0.00000000000000000001");
        assertThat(spec.getRating()).isEqualByComparingTo("300.12345678901234567891");
        verify(repository, never()).getReferenceById(11L);
    }

    @Test
    void accumulatesDeltasExactlyRegardlessOfRowOrder() {
        var repository = mock(CharacterSpecRepository.class);
        var ids = List.of(1L);
        var periods = List.of(102);
        var large = new BigDecimal("10000000000000000000000000000000000000000");
        var increase = new CharacterSpecScoreRow(1, 11, BigDecimal.ZERO, large);
        var fraction = new CharacterSpecScoreRow(1, 12, BigDecimal.ZERO, new BigDecimal("0.123456789012345678901"));
        var decrease = new CharacterSpecScoreRow(1, 13, large, BigDecimal.ZERO);
        when(repository.findSeasonScoresForCharacters(ids, periods))
                .thenReturn(List.of(increase, fraction, decrease), List.of(decrease, increase, fraction));
        when(repository.getReferenceById(any())).thenAnswer(invocation -> new CharacterSpec());
        var service = new CharacterUpdateService(repository);

        var first = service.updateCharacterSpecs(ids, periods);
        var reordered = service.updateCharacterSpecs(ids, periods);

        assertThat(first.specsChanged()).isEqualTo(3);
        assertThat(first.ratingDelta()).isEqualByComparingTo("0.123456789012345678901");
        assertThat(reordered.ratingDelta()).isEqualByComparingTo(first.ratingDelta());
    }

    @Test
    void reportsFractionalAndRepeatingMeansWithoutBinaryFloatingPoint() {
        assertThat(new RatingUpdateResults(2, new BigDecimal("0.3")).averageDelta())
                .isEqualByComparingTo("0.15");
        assertThat(new RatingUpdateResults(2,
                new BigDecimal("20000000000000000000000000000000000000000.246913578024691357802")).averageDelta())
                .isEqualByComparingTo("10000000000000000000000000000000000000000.123456789012345678901");
        assertThat(new RatingUpdateResults(3, BigDecimal.ONE).averageDelta())
                .isEqualTo(BigDecimal.ONE.divide(BigDecimal.valueOf(3), MathContext.DECIMAL128));
        assertThat(new RatingUpdateResults(0, BigDecimal.ZERO).averageDelta()).isZero();
    }
}
