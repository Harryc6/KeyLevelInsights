package com.kli.backend.blizzard.leaderboards;

import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.leaderboards.dto.LeaderboardDetails;
import com.kli.backend.blizzard.leaderboards.dto.LeaderboardIndex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.function.Function;

@Service
public class LeaderboardCollectionService {

    private static final Logger log = LoggerFactory.getLogger(LeaderboardCollectionService.class);

    private final LeaderboardClient client;

    private final LeaderboardImportService importService;

    public LeaderboardCollectionService(LeaderboardClient client, LeaderboardImportService importService) {
        this.client = client;
        this.importService = importService;
    }

    public ImportResult updateLeaderboards(int realmId, Region region) {
        LeaderboardIndex index = client.fetchLeaderboardIndex(realmId, region);
        return importTargets(index.leaderboards(), ref -> client.fetchLeaderboard(ref.key().href()), realmId, region);
    }

    public ImportResult updateLeaderboards(URI uri, int realmId, Region region) {
        LeaderboardIndex index = client.fetchLeaderboardIndex(uri);
        return importTargets(index.leaderboards(), ref -> client.fetchLeaderboard(ref.key().href()), realmId, region);
    }

    public ImportResult backfillLeaderboards(List<Integer> dungeonIds, int realmId, Region region, int period) {
        ImportResult result = importTargets(dungeonIds, dungeonId -> client.fetchHistoricalLeaderboard(realmId, dungeonId, period, region), realmId, region);

        if (result.unavailableBoards() > 0) {
            log.warn("Historical leaderboard gaps: region={} realm={} period={} unavailableBoards={}/{}",
                    region, realmId, period, result.unavailableBoards(), dungeonIds.size());
        }
        return result;
    }

    private <T> ImportResult importTargets(Iterable<T> targets, Function<T, Optional<LeaderboardDetails>> fetch, int realmId, Region region) {
        final int windowSize = 2;
        Iterator<T> entries = targets.iterator();
        HashSet<Future<Optional<LeaderboardDetails>>> pending = new HashSet<>();
        ImportResult sum = ImportResult.NONE;

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            ExecutorCompletionService<Optional<LeaderboardDetails>> completed = new ExecutorCompletionService<>(executor);

            try {
                while (entries.hasNext() || !pending.isEmpty()) {
                    while (entries.hasNext() && pending.size() < windowSize) {
                        T target = entries.next();
                        pending.add(completed.submit(() -> fetch.apply(target)));
                    }

                    Future<Optional<LeaderboardDetails>> finished = completed.take();
                    pending.remove(finished);
                    Optional<LeaderboardDetails> board = finished.get();
                    sum = sum.add(board.map(leaderboard -> importDungeon(leaderboard, realmId, region)).orElse(ImportResult.UNAVAILABLE_BOARD));
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted collecting realm " + realmId + " in " + region, e);
            } catch (ExecutionException e) {
                throw new IllegalStateException("Fetch failed for realm " + realmId + " in " + region, e.getCause());
            } finally {
                // Empty on success. On failure, stop outstanding work where possible.
                pending.forEach(future -> future.cancel(true));
            }
        }
        return sum;
    }

    private ImportResult importDungeon(LeaderboardDetails details, int realmId, Region region) {
        long start = System.nanoTime();
        ImportResult result;
        try {
            result = importService.importLeaderboard(details, realmId, region);
        } catch (RuntimeException cause) {
            throw new IllegalStateException("Leaderboard import failed: region=%s realm=%d dungeon=%d period=%d".formatted(region, realmId, details.dungeonId(), details.period()), cause);
        }
        long imported = System.nanoTime();
        log.debug("Imported leaderboard: region={} realm={} dungeon={} period={} groupsSeen={} runsAdded={} charactersAdded={} characterSpecsAdded={} importMs={}",
                region, realmId, details.dungeonId(), details.period(), details.groups().size(),
                result.runsAdded(), result.charactersAdded(), result.characterSpecsAdded(),
                TimeUnit.NANOSECONDS.toMillis(imported - start));

        return result;
    }

}
