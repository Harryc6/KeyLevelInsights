package com.kli.backend.builds;

import com.kli.backend.blizzard.DungeonCollectionProperties;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.profiles.CharacterBuildService;
import com.kli.backend.blizzard.specializations.SpecializationCatalogue;
import com.kli.backend.characters.CharacterSpecRepository;
import com.kli.backend.characters.RankedSpecEntry;
import org.junit.jupiter.api.Test;
import org.mockito.MockMakers;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.mockito.Mockito.*;

class CharacterBuildRefreshCoordinatorTest {
    private final CharacterSpecRepository specs = mock(CharacterSpecRepository.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final CharacterBuildService builds = mock(CharacterBuildService.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final CharacterBuildRefreshCoordinator coordinator = new CharacterBuildRefreshCoordinator(specs, builds,
            new DungeonCollectionProperties(Set.of(Region.EU, Region.TW)),
            mock(SpecializationCatalogue.class, withSettings().mockMaker(MockMakers.SUBCLASS)));

    @Test
    void refreshesEveryCandidateIncludingCrossRegionCutoffTies() {
        var first = new RankedSpecEntry(40, "Leader", "khadgar", "eu", BigDecimal.TEN, 1, 101);
        var euTie = new RankedSpecEntry(41, "Tied", "khadgar", "eu", BigDecimal.ONE, 2, 101);
        var twTie = new RankedSpecEntry(42, "Tied", "world-tree", "tw", BigDecimal.ONE, 2, 101);
        when(specs.findTopOnePercentBySpec(eq(105), argThat(regions -> Set.copyOf(regions).equals(Set.of("eu", "tw")))))
                .thenReturn(List.of(first, euTie, twTie));

        coordinator.refreshSpecialization(18, 105);

        verify(builds).refreshBuild(18, 105, first);
        verify(builds).refreshBuild(18, 105, euTie);
        verify(builds).refreshBuild(18, 105, twTie);
        verifyNoMoreInteractions(builds);
    }

    @Test
    void emptyCohortDoesNotRefreshProfiles() {
        when(specs.findTopOnePercentBySpec(eq(105), anyCollection())).thenReturn(List.of());
        coordinator.refreshSpecialization(18, 105);
        verifyNoInteractions(builds);
    }
}
