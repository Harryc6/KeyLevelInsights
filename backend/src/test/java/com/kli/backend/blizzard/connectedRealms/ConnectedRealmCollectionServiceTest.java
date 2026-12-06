package com.kli.backend.blizzard.connectedRealms;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import com.kli.backend.blizzard.DungeonCollectionProperties;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.connectedRealms.dto.ConnectedRealmDetails;
import com.kli.backend.blizzard.connectedRealms.dto.ConnectedRealmIndex;
import com.kli.backend.blizzard.dto.BlizzardHref;
import com.kli.backend.blizzard.dto.BlizzardIdReference;
import com.kli.backend.blizzard.leaderboards.ImportResult;
import com.kli.backend.blizzard.leaderboards.LeaderboardCollectionService;
import com.kli.backend.blizzard.seasons.SeasonClient;
import com.kli.backend.blizzard.seasons.dto.SeasonDetails;
import com.kli.backend.metadata.SeasonRepository;
import org.junit.jupiter.api.Test;
import org.mockito.MockMakers;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class ConnectedRealmCollectionServiceTest {
    private final ConnectedRealmClient client = mock(ConnectedRealmClient.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final LeaderboardCollectionService leaderboards = mock(LeaderboardCollectionService.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final SeasonClient seasonClient = mock(SeasonClient.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final SeasonRepository seasonRepository = mock(SeasonRepository.class, withSettings().mockMaker(MockMakers.SUBCLASS));

    @Test
    void reportsTheFailedRegionAndStillCollectsAndReportsAnotherRegion() {
        var properties = new DungeonCollectionProperties(Set.of(Region.EU, Region.CN));
        var service = new ConnectedRealmCollectionService(client, leaderboards, seasonClient, seasonRepository, properties);
        var failure = new IllegalStateException("Regional index unavailable");
        var realm = new BlizzardHref(URI.create("https://example.test/connected-realm/42"));
        var board = new BlizzardHref(URI.create("https://example.test/connected-realm/42/mythic-leaderboard/index"));
        when(client.fetchConnectedRealmIndex(Region.EU)).thenThrow(failure);
        when(client.fetchConnectedRealmIndex(Region.CN)).thenReturn(new ConnectedRealmIndex(null, List.of(realm)));
        when(client.fetchConnectedRealm(realm.href())).thenReturn(new ConnectedRealmDetails(
                null, 42, false, null, null, List.of(), board, null));
        when(leaderboards.updateLeaderboards(board.href(), 42, Region.CN)).thenReturn(new ImportResult(2, 4, 5, 0));

        // Logs are the coordinator's outcome report. Check the region and cause, not the message wording.
        var logger = (Logger) LoggerFactory.getLogger(ConnectedRealmCollectionService.class);
        var events = new ListAppender<ILoggingEvent>();
        events.start();
        logger.addAppender(events);
        try {
            service.updateLeaderboards();
            verify(leaderboards).updateLeaderboards(board.href(), 42, Region.CN);
            verify(client, never()).fetchConnectedRealmIndex(Region.US);
            verify(client, never()).fetchConnectedRealmIndex(Region.KR);
            verify(client, never()).fetchConnectedRealmIndex(Region.TW);
            assertTrue(events.list.stream().anyMatch(event -> event.getLevel() == Level.ERROR
                    && hasRegion(event, Region.EU) && event.getThrowableProxy() instanceof ThrowableProxy cause
                    && cause.getThrowable() == failure), "EU should report its original failure");
            assertTrue(events.list.stream().anyMatch(event -> event.getLevel() == Level.INFO
                    && hasRegion(event, Region.CN)), "CN should report completion despite the EU failure");
        } finally {
            logger.detachAppender(events);
            events.stop();
        }
    }

    @Test
    void backfillsOnlyEachRegionsSeasonPeriodsAndReportsCompletionWhenNoRunsAreAdded() {
        int seasonId = 9;
        var dungeonIds = List.of(2, 399);
        var properties = new DungeonCollectionProperties(Set.of(Region.EU, Region.TW));
        var service = new ConnectedRealmCollectionService(client, leaderboards, seasonClient, seasonRepository, properties);
        when(seasonRepository.findDungeonIdsBySeasonId(seasonId)).thenReturn(dungeonIds);
        when(seasonClient.fetchSeason(seasonId, Region.EU)).thenReturn(new SeasonDetails(null, seasonId, null, null,
                List.of(new BlizzardIdReference(null, 882), new BlizzardIdReference(null, 884)), null));
        when(seasonClient.fetchSeason(seasonId, Region.TW)).thenReturn(new SeasonDetails(null, seasonId, null, null,
                List.of(new BlizzardIdReference(null, 883)), null));
        givenSingleRealm(Region.EU, 1080);
        givenSingleRealm(Region.TW, 5736);
        when(leaderboards.backfillLeaderboards(anyList(), anyInt(), any(Region.class), anyInt()))
                .thenReturn(ImportResult.NONE);
        when(leaderboards.backfillLeaderboards(dungeonIds, 1080, Region.EU, 882)).thenReturn(new ImportResult(0, 0, 0, 1));

        var logger = (Logger) LoggerFactory.getLogger(ConnectedRealmCollectionService.class);
        var events = new ListAppender<ILoggingEvent>();
        events.start();
        logger.addAppender(events);
        try {
            service.updateSeasonLeaderboards(seasonId);

            verify(leaderboards).backfillLeaderboards(dungeonIds, 1080, Region.EU, 882);
            verify(leaderboards).backfillLeaderboards(dungeonIds, 1080, Region.EU, 884);
            verify(leaderboards).backfillLeaderboards(dungeonIds, 5736, Region.TW, 883);
            verifyNoMoreInteractions(leaderboards);
            assertCompletedReplay(events, Region.EU, "2/2", 1);
            assertCompletedReplay(events, Region.TW, "1/1", 0);
        } finally {
            logger.detachAppender(events);
            events.stop();
        }
    }

    private void givenSingleRealm(Region region, int realmId) {
        var href = new BlizzardHref(URI.create("https://example.test/connected-realm/" + realmId));
        when(client.fetchConnectedRealmIndex(region)).thenReturn(new ConnectedRealmIndex(null, List.of(href)));
        when(client.fetchConnectedRealm(href.href())).thenReturn(new ConnectedRealmDetails(
                null, realmId, false, null, null, List.of(), null, null));
    }

    private static void assertCompletedReplay(ListAppender<ILoggingEvent> events, Region region, String fraction, int unavailable) {
        assertTrue(events.list.stream().anyMatch(event -> event.getLevel() == Level.INFO && hasRegion(event, region)
                        && event.getFormattedMessage().contains("realmPeriods=" + fraction + " ")
                        && event.getFormattedMessage().contains("runsAdded=0 ")
                        && event.getFormattedMessage().contains("unavailableBoards=" + unavailable)),
                () -> "Expected completed " + region + " replay with " + fraction + " realm-periods and no new runs");
        assertTrue(events.list.stream().anyMatch(event -> hasRegion(event, region)
                        && event.getFormattedMessage().startsWith("Collection complete")
                        && event.getFormattedMessage().contains("unavailableBoards=" + unavailable)),
                () -> "Expected regional summary with " + unavailable + " unavailable boards for " + region);
    }

    private static boolean hasRegion(ILoggingEvent event, Region region) {
        return event.getArgumentArray() != null && Arrays.asList(event.getArgumentArray()).contains(region);
    }
}
