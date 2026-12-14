package com.kli.backend.blizzard.leaderboards;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.dto.BlizzardHref;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;
import com.kli.backend.blizzard.leaderboards.dto.LeaderboardDetails;
import com.kli.backend.blizzard.leaderboards.dto.LeaderboardIndex;
import org.junit.jupiter.api.Test;
import org.mockito.MockMakers;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LeaderboardCollectionServiceTest {
    @Test
    void failedImportCancelsTheRestOfTheWindowWithoutFetchingTheNextDungeon() {
        var client = mock(LeaderboardClient.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        var importer = mock(LeaderboardImportService.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        var service = new LeaderboardCollectionService(client, importer);
        var b = entry(250);
        var next = entry(589);
        var window = List.of(entry(249), b, entry(399), entry(584), entry(585),
                entry(586), entry(587), entry(588), next);
        var index = new LeaderboardIndex(null, window);
        var detailsB = new LeaderboardDetails(null, null, 1090, null, null, null,
                List.of(), List.of(), b.id(), b.name());
        when(client.fetchLeaderboardIndex(1080, Region.EU)).thenReturn(index);

        var started = new CountDownLatch(7);
        var interrupted = new CountDownLatch(7);
        var blocked = new CountDownLatch(1);
        for (var board : window) {
            if (board == b || board == next) continue;
            when(client.fetchLeaderboard(board.key().href())).thenAnswer(invocation -> {
                started.countDown();
                try {
                    blocked.await(5, TimeUnit.SECONDS);
                    throw new AssertionError("Outstanding fetch was not cancelled");
                } catch (InterruptedException ex) {
                    interrupted.countDown();
                    Thread.currentThread().interrupt();
                    throw ex;
                }
            });
        }
        when(client.fetchLeaderboard(b.key().href())).thenAnswer(invocation -> {
            assertTrue(started.await(5, TimeUnit.SECONDS), "The prefetch window did not fill");
            return Optional.of(detailsB);
        });
        var failure = new IllegalStateException("Unexpected import failure in dungeon B");
        when(importer.importLeaderboard(detailsB, 1080, Region.EU)).thenThrow(failure);

        var thrown = assertThrows(IllegalStateException.class, () -> service.updateLeaderboards(1080, Region.EU));
        assertSame(failure, thrown.getCause());
        assertThat(thrown.getMessage().split("\\s+")).contains("region=eu", "realm=1080", "dungeon=250", "period=1090");
        assertThat(interrupted.getCount()).isZero();
        verify(importer, only()).importLeaderboard(detailsB, 1080, Region.EU);
        verify(client, never()).fetchLeaderboard(next.key().href());
    }

    @Test
    void warnsOnceForTwoMissingBoardsAndNotForTheNextAvailablePeriod() {
        var client = mock(LeaderboardClient.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        var importer = mock(LeaderboardImportService.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        var service = new LeaderboardCollectionService(client, importer);
        int realm = 7130;
        var region = Region.TW;
        var empty = new LeaderboardDetails(null, null, 866, null, null, null, List.of(), List.of(), 391, "Streets");
        var next = new LeaderboardDetails(null, null, 867, null, null, null, List.of(), List.of(), 391, "Streets");
        when(client.fetchHistoricalLeaderboard(realm, 166, 866, region)).thenReturn(Optional.empty());
        when(client.fetchHistoricalLeaderboard(realm, 169, 866, region)).thenReturn(Optional.empty());
        when(client.fetchHistoricalLeaderboard(realm, 391, 866, region)).thenReturn(Optional.of(empty));
        when(client.fetchHistoricalLeaderboard(realm, 391, 867, region)).thenReturn(Optional.of(next));
        when(importer.importLeaderboard(empty, realm, region)).thenReturn(ImportResult.NONE);
        when(importer.importLeaderboard(next, realm, region)).thenReturn(ImportResult.NONE);

        var logger = (Logger) LoggerFactory.getLogger(LeaderboardCollectionService.class);
        var events = new ListAppender<ILoggingEvent>();
        events.start();
        logger.addAppender(events);
        try {
            assertEquals(2, service.backfillLeaderboards(List.of(166, 169, 391), realm, region, 866).unavailableBoards());
            assertEquals(0, service.backfillLeaderboards(List.of(391), realm, region, 867).unavailableBoards());

            assertThat(events.list).filteredOn(event -> event.getLevel() == Level.WARN)
                    .extracting(ILoggingEvent::getFormattedMessage).singleElement().asString()
                    .contains("region=tw", "realm=7130", "period=866", "unavailableBoards=2/3");
        } finally {
            logger.detachAppender(events);
            events.stop();
        }
    }

    private static BlizzardNamedRef entry(int dungeonId) {
        URI uri = URI.create("https://eu.api.blizzard.com/data/wow/connected-realm/1080/mythic-leaderboard/"
                + dungeonId + "/period/1090?namespace=dynamic-eu");
        return new BlizzardNamedRef(new BlizzardHref(uri), "Dungeon " + dungeonId, dungeonId);
    }
}
