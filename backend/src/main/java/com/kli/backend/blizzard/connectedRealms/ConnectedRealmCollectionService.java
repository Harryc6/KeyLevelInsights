package com.kli.backend.blizzard.connectedRealms;

import com.kli.backend.blizzard.DungeonCollectionProperties;
import com.kli.backend.blizzard.connectedRealms.dto.ConnectedRealmDetails;
import com.kli.backend.blizzard.connectedRealms.dto.ConnectedRealmIndex;
import com.kli.backend.blizzard.dto.BlizzardHref;
import com.kli.backend.blizzard.dto.BlizzardIdReference;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.leaderboards.ImportResult;
import com.kli.backend.blizzard.leaderboards.LeaderboardCollectionService;
import com.kli.backend.blizzard.seasons.SeasonClient;
import com.kli.backend.metadata.SeasonRepository;
import org.apache.commons.lang3.time.DurationFormatUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

@Service
public class ConnectedRealmCollectionService {

    private static final Logger log = LoggerFactory.getLogger(ConnectedRealmCollectionService.class);

    private final ConnectedRealmClient client;

    private final LeaderboardCollectionService collectionService;
    
    private final SeasonClient seasonClient;

    private final SeasonRepository seasonRepository;

    private final DungeonCollectionProperties properties;

    public ConnectedRealmCollectionService(ConnectedRealmClient client, LeaderboardCollectionService collectionService, SeasonClient seasonClient, SeasonRepository seasonRepository, DungeonCollectionProperties properties) {
        this.client = client;
        this.collectionService = collectionService;
        this.seasonClient = seasonClient;
        this.seasonRepository = seasonRepository;
        this.properties = properties;
    }

    public void updateLeaderboards() {
        log.info("Starting all realms leaderboard collection");
        Instant start = Instant.now();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            ExecutorCompletionService<ImportResult> completed = new ExecutorCompletionService<>(executor);
            Map<Future<ImportResult>, Region> pending = new HashMap<>();

            for (Region region : properties.enabledRegions()) {
                Future<ImportResult> ticket = completed.submit(() -> updateRegionLeaderboard(region));
                pending.put(ticket, region);
            }

            processRegions(completed, pending);
        }
        Instant end = Instant.now();
        log.info("All realms leaderboard collection finished in {}",
                DurationFormatUtils.formatDurationHMS(Duration.between(start, end).toMillis()));
    }

    public void updateSeasonLeaderboards(int season) {
        log.info("Updating all leaderboards for season={}", season);
        Instant seasonStart = Instant.now();
        List<Integer> dungeonIds = seasonRepository.findDungeonIdsBySeasonId(season);
        if (dungeonIds.isEmpty()) {
            log.warn("No dungeons found for season {}", season);
            return;
        }

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            ExecutorCompletionService<ImportResult> completed = new ExecutorCompletionService<>(executor);
            Map<Future<ImportResult>, Region> pending = new HashMap<>();

            for (Region region : properties.enabledRegions()) {
                Future<ImportResult> ticket = completed.submit(() -> backfillRegionSeason(region, season, dungeonIds));
                pending.put(ticket, region);
            }

            processRegions(completed, pending);
        }

        Instant seasonEnd = Instant.now();
        log.info("All realms leaderboard collection for season={} finished in {}",
                season, DurationFormatUtils.formatDurationHMS(Duration.between(seasonStart, seasonEnd).toMillis()));
    }

    private void processRegions(ExecutorCompletionService<ImportResult> completed, Map<Future<ImportResult>, Region> pending) {
        try {
            while (!pending.isEmpty()) {
                var future = completed.take();
                Region region = pending.remove(future);
                try {
                    var result = future.get();
                    log.info("Collection complete for region={}: runsAdded={} charactersAdded={} characterSpecsAdded={} unavailableBoards={}",
                            region, result.runsAdded(), result.charactersAdded(), result.characterSpecsAdded(), result.unavailableBoards());
                } catch (ExecutionException e) {
                    log.error("Collection failed for region={}", region, e.getCause());
                }
            }
        } catch (InterruptedException e) {
            pending.keySet().forEach(future -> future.cancel(true));
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for regional collection", e);
        }
    }

    public ImportResult updateRegionLeaderboard(Region region) {
        ConnectedRealmIndex index = client.fetchConnectedRealmIndex(region);
        ImportResult sum = ImportResult.NONE;
        for (BlizzardHref realmHref : index.realmHrefs()) {
            ConnectedRealmDetails realm = client.fetchConnectedRealm(realmHref.href());
            log.debug("Updating connected realm: id={} region={}", realm.id(), region);
            sum = sum.add(collectionService.updateLeaderboards(realm.leaderboardHref().href(), realm.id(), region));
        }
        return sum;
    }

    private ImportResult backfillRegionSeason(Region region, int seasonId, List<Integer> dungeonIds) {
        List<Integer> seasonPeriods = seasonClient.fetchSeason(seasonId, region).periods().stream().map(BlizzardIdReference::id).toList();
        if (seasonPeriods.isEmpty()) {
            log.warn("No season periods found for season {}", seasonId);
            return ImportResult.NONE;
        }
        ConnectedRealmIndex index = client.fetchConnectedRealmIndex(region);
        long total = (long) index.realmHrefs().size() * seasonPeriods.size();
        long completed = 0;
        long lastReport = System.nanoTime();
        long reportInterval = TimeUnit.SECONDS.toNanos(30);
        ImportResult sum = ImportResult.NONE;
        log.info("Starting backfill: season={} region={} realmPeriods={}", seasonId, region, total);
        for (BlizzardHref realmHref : index.realmHrefs()) {
            ConnectedRealmDetails realm = client.fetchConnectedRealm(realmHref.href());

            for (int period : seasonPeriods) {
                sum = sum.add(collectionService.backfillLeaderboards(dungeonIds, realm.id(), region, period));
                completed++;

                long now = System.nanoTime();
                if (now - lastReport >= reportInterval || completed == total) {
                    log.info("Backfill: season={} region={} realmPeriods={}/{} lastRealm={} lastPeriod={} runsAdded={} charactersAdded={} characterSpecsAdded={} unavailableBoards={}",
                            seasonId, region, completed, total, realm.id(), period, sum.runsAdded(), sum.charactersAdded(), sum.characterSpecsAdded(), sum.unavailableBoards());
                    lastReport = now;
                }
            }
        }
        return sum;
    }

}
