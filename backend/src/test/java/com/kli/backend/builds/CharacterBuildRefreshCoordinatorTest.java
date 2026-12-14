package com.kli.backend.builds;

import com.kli.backend.blizzard.DungeonCollectionProperties;
import com.kli.backend.blizzard.dto.BlizzardIdRef;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.profiles.CharacterBuildService;
import com.kli.backend.blizzard.seasons.SeasonClient;
import com.kli.backend.blizzard.seasons.dto.SeasonIndex;
import com.kli.backend.blizzard.specializations.SpecializationCatalogue;
import com.kli.backend.blizzard.specializations.dto.SpecializationDetails;
import com.kli.backend.characters.CharacterSpecRepository;
import com.kli.backend.characters.RankedSpecEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockMakers;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class CharacterBuildRefreshCoordinatorTest {
    private final CharacterSpecRepository specs = mock(CharacterSpecRepository.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final CharacterBuildService builds = mock(CharacterBuildService.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final SpecializationCatalogue catalogue = mock(SpecializationCatalogue.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final SeasonClient seasons = mock(SeasonClient.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final CharacterBuildRefreshCoordinator coordinator = new CharacterBuildRefreshCoordinator(specs, builds,
            new DungeonCollectionProperties(Set.of(Region.EU, Region.TW)), catalogue, seasons);

    @ParameterizedTest
    @CsvSource({"0, 0", "-1, 0", "4, -1", "4, 4", "4, 5"})
    void invalidPartitionIsRejectedBeforeCollection(int count, int partition) {
        assertThrows(IllegalArgumentException.class, () -> coordinator.refreshSpecializations(count, partition));
        verifyNoInteractions(seasons, catalogue, specs, builds);
    }

    @Test
    void refreshesTheSelectedPartitionAcrossSpecializations() {
        var current = new BlizzardIdRef(null, 19);
        when(seasons.fetchSeasonIndex(Region.EU)).thenReturn(new SeasonIndex(null, List.of(current), current));
        when(catalogue.getSpecs()).thenReturn(List.of(
                new SpecializationDetails(null, 105, null, "Restoration", null, null, null),
                new SpecializationDetails(null, 270, null, "Mistweaver", null, null, null)));
        var druid = new RankedSpecEntry(43, "Druid", "khadgar", "eu", BigDecimal.TEN, 1, 100);
        var monk = new RankedSpecEntry(47, "Monk", "world-tree", "tw", BigDecimal.ONE, 2, 150);
        when(specs.findTopOnePercentBySpec(eq(105), anyCollection(), eq(4), eq(3))).thenReturn(List.of(druid));
        when(specs.findTopOnePercentBySpec(eq(270), anyCollection(), eq(4), eq(3))).thenReturn(List.of(monk));

        coordinator.refreshSpecializations(4, 3);

        verify(seasons, only()).fetchSeasonIndex(Region.EU);
        verify(builds).refreshBuild(19, 105, druid);
        verify(builds).refreshBuild(19, 270, monk);
        verifyNoMoreInteractions(builds);
    }

    @Test
    void failedSeasonLookupDoesNotRefreshBuildsUnderAnAssumedSeason() {
        var failure = new IllegalStateException("Season index unavailable");
        when(seasons.fetchSeasonIndex(Region.EU)).thenThrow(failure);

        var error = assertThrows(IllegalStateException.class, () -> coordinator.refreshSpecializations(4, 0));

        assertThat(error).isSameAs(failure);
        verifyNoInteractions(specs, builds);
    }

    @Test
    void refreshesEveryCandidateIncludingCrossRegionCutoffTies() {
        var first = new RankedSpecEntry(40, "Leader", "khadgar", "eu", BigDecimal.TEN, 1, 101);
        var euTie = new RankedSpecEntry(41, "Tied", "khadgar", "eu", BigDecimal.ONE, 2, 101);
        var twTie = new RankedSpecEntry(42, "Tied", "world-tree", "tw", BigDecimal.ONE, 2, 101);
        when(specs.findTopOnePercentBySpec(eq(105),
                argThat(regions -> Set.copyOf(regions).equals(Set.of("eu", "tw"))), eq(1), eq(0)))
                .thenReturn(List.of(first, euTie, twTie));

        coordinator.refreshSpecialization(18, 105);

        verify(builds).refreshBuild(18, 105, first);
        verify(builds).refreshBuild(18, 105, euTie);
        verify(builds).refreshBuild(18, 105, twTie);
        verifyNoMoreInteractions(builds);
    }

    @Test
    void refreshesAnotherCandidateWhileEarlierCandidatesAreStillRunning() {
        var candidates = IntStream.rangeClosed(1, 5)
                .mapToObj(id -> new RankedSpecEntry(id, "Player" + id, "khadgar", "eu", BigDecimal.ONE, 1, 500))
                .toList();
        when(specs.findTopOnePercentBySpec(eq(105), anyCollection(), eq(1), eq(0))).thenReturn(candidates);
        var firstFourStarted = new CountDownLatch(4);
        var fifthStarted = new CountDownLatch(1);
        doAnswer(call -> {
            RankedSpecEntry candidate = call.getArgument(2);
            if (candidate.characterId() == 5) {
                fifthStarted.countDown();
            } else {
                firstFourStarted.countDown();
                // Only the fourth candidate can finish until the coordinator refills the window.
                var gate = candidate.characterId() == 4 ? firstFourStarted : fifthStarted;
                assertThat(gate.await(5, TimeUnit.SECONDS)).isTrue();
            }
            return null;
        }).when(builds).refreshBuild(eq(18), eq(105), any());

        coordinator.refreshSpecialization(18, 105);

        candidates.forEach(candidate -> verify(builds).refreshBuild(18, 105, candidate));
    }

    @Test
    void workerFailureInterruptsOutstandingRefreshAndPreservesCause() {
        var slow = new RankedSpecEntry(40, "Slow", "khadgar", "eu", BigDecimal.TEN, 1, 200);
        var failed = new RankedSpecEntry(41, "Failed", "khadgar", "eu", BigDecimal.ONE, 2, 200);
        when(specs.findTopOnePercentBySpec(eq(105), anyCollection(), eq(1), eq(0))).thenReturn(List.of(slow, failed));
        var started = new CountDownLatch(1);
        var interrupted = new CountDownLatch(1);
        var failure = new IllegalStateException("Profile fetch failed");
        doAnswer(call -> {
            started.countDown();
            try {
                new CountDownLatch(1).await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                interrupted.countDown();
                Thread.currentThread().interrupt();
            }
            return null;
        }).when(builds).refreshBuild(18, 105, slow);
        doAnswer(call -> {
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            throw failure;
        }).when(builds).refreshBuild(18, 105, failed);

        var error = assertThrows(IllegalStateException.class, () -> coordinator.refreshSpecialization(18, 105));

        assertThat(error).hasCause(failure);
        assertThat(interrupted.getCount()).isZero();
    }

    @Test
    void emptyCohortDoesNotRefreshProfiles() {
        when(specs.findTopOnePercentBySpec(eq(105), anyCollection(), eq(1), eq(0))).thenReturn(List.of());
        coordinator.refreshSpecialization(18, 105);
        verifyNoInteractions(builds);
    }
}
