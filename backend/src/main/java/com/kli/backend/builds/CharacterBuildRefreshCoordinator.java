package com.kli.backend.builds;

import com.kli.backend.blizzard.DungeonCollectionProperties;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.profiles.CharacterBuildService;
import com.kli.backend.blizzard.seasons.SeasonClient;
import com.kli.backend.blizzard.specializations.SpecializationCatalogue;
import com.kli.backend.blizzard.specializations.dto.SpecializationDetails;
import com.kli.backend.characters.CharacterSpecRepository;
import com.kli.backend.characters.RankedSpecEntry;
import org.apache.commons.lang3.time.DurationFormatUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;

@Service
public class CharacterBuildRefreshCoordinator {

    private static final Logger log = LoggerFactory.getLogger(CharacterBuildRefreshCoordinator.class);

    private final CharacterSpecRepository specs;

    private final CharacterBuildService builds;

    private final List<String> regionCodes;

    private final SpecializationCatalogue specCatalogue;

    private final SeasonClient seasonClient;

    public CharacterBuildRefreshCoordinator(CharacterSpecRepository specs, CharacterBuildService builds, DungeonCollectionProperties properties, SpecializationCatalogue specCatalogue, SeasonClient seasonClient) {
        this.specs = specs;
        this.builds = builds;
        this.regionCodes = properties.enabledRegions().stream().map(Region::toString).toList();
        this.specCatalogue = specCatalogue;
        this.seasonClient = seasonClient;
    }

    public void refreshSpecialization(int seasonId, int specId) {
        refreshSpecialization(seasonId, specId, 1, 0);
    }

    public void refreshSpecializations(int partitionCount, int partition) {
        if (partition < 0 || partition >= partitionCount) {
            throw new IllegalArgumentException("Invalid partition %d for partition count %d".formatted(partition, partitionCount));
        }
        Instant start = Instant.now();
        int seasonId = seasonClient.fetchSeasonIndex(Region.EU).currentSeason().id();

        List<SpecializationDetails> specs = specCatalogue.getSpecs();
        for (SpecializationDetails spec : specs) {
            refreshSpecialization(seasonId, spec.id(), partitionCount, partition);
        }
        log.info("Finished build refresh: season={} specs={} partition={}/{} time={}", seasonId, specs.size(), partition + 1,
                partitionCount, DurationFormatUtils.formatDurationHMS(Duration.between(start, Instant.now()).toMillis()));
    }

    /** Call after ratings for the supplied season have been calculated across all enabled regions. */
    private void refreshSpecialization(int seasonId, int specId, int partitionCount, int partition) {
        Instant start = Instant.now();
        List<RankedSpecEntry> candidates = specs.findTopOnePercentBySpec(specId, regionCodes, partitionCount, partition);
        log.info("Starting build refresh: season={} spec={} candidates={} partition={}/{}", seasonId, specId,
                candidates.size(), partition + 1, partitionCount);
        refreshCandidates(seasonId, specId, candidates);
        log.info("Finished build refresh: season={} spec={} candidates={} time={}", seasonId, specId, candidates.size(),
                DurationFormatUtils.formatDurationHMS(Duration.between(start, Instant.now()).toMillis()));
    }

    private void refreshCandidates(int seasonId, int specId, List<RankedSpecEntry> candidates) {
        Set<Future<Void>> pending = new HashSet<>();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            try {
                concurrentRefresh(seasonId, specId, executor, candidates, pending);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted refreshing builds for spec " + specId, e);
            } catch (ExecutionException e) {
                throw new IllegalStateException("Failed refreshing builds for spec " + specId, e.getCause());
            } finally {
                pending.forEach(future -> future.cancel(true));
            }
        }
    }

    private void concurrentRefresh(int seasonId, int specId, ExecutorService executor, List<RankedSpecEntry> candidates,
                                   Set<Future<Void>> pending) throws InterruptedException, ExecutionException {
        final int windowSize = 4;
        Iterator<RankedSpecEntry> entries = candidates.iterator();
        ExecutorCompletionService<Void> completed = new ExecutorCompletionService<>(executor);
        while (entries.hasNext() || !pending.isEmpty()) {
            while (entries.hasNext() && pending.size() < windowSize) {
                RankedSpecEntry candidate = entries.next();
                pending.add(completed.submit(() -> builds.refreshBuild(seasonId, specId, candidate), null));
            }
            Future<Void> finished = completed.take();
            pending.remove(finished);
            finished.get();
        }
    }


}
