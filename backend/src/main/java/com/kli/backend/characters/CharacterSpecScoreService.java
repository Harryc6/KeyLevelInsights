package com.kli.backend.characters;

import com.kli.backend.blizzard.DungeonCollectionProperties;
import com.kli.backend.blizzard.dto.BlizzardIdReference;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.seasons.SeasonClient;
import com.kli.backend.blizzard.seasons.dto.SeasonDetails;
import com.kli.backend.blizzard.seasons.dto.SeasonIndex;
import org.apache.commons.lang3.time.DurationFormatUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

@Service
public class CharacterSpecScoreService {

    private static final Logger log = LoggerFactory.getLogger(CharacterSpecScoreService.class);

    private final CharacterRepository characterRepository;

    private final SeasonClient seasonClient;

    private final CharacterUpdateService updateService;

    private final DungeonCollectionProperties properties;

    public CharacterSpecScoreService(CharacterRepository characterRepository, SeasonClient seasonClient, CharacterUpdateService updateService, DungeonCollectionProperties properties) {
        this.characterRepository = characterRepository;
        this.seasonClient = seasonClient;
        this.updateService = updateService;
        this.properties = properties;
    }

    public void updateAllSpecRatings() {
        log.info("Starting all realms spec rating update");
        Instant start = Instant.now();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            ExecutorCompletionService<RatingUpdateResults> completed = new ExecutorCompletionService<>(executor);
            Map<Future<RatingUpdateResults>, Region> pending = new HashMap<>();

            for (Region region : properties.enabledRegions()) {
                Future<RatingUpdateResults> ticket = completed.submit(() -> updateRegionSpecScore(region));
                pending.put(ticket, region);
            }

            processRegions(completed, pending);
        }
        Instant end = Instant.now();
        log.info("All realms spec rating update finished in {}",
                DurationFormatUtils.formatDurationHMS(Duration.between(start, end).toMillis()));
    }

    private void processRegions(ExecutorCompletionService<RatingUpdateResults> completed, Map<Future<RatingUpdateResults>, Region> pending) {
        try {
            while (!pending.isEmpty()) {
                var future = completed.take();
                Region region = pending.remove(future);
                try {
                    var result = future.get();
                    log.info("Specialization update for region={}: specUpdates={} totalDelta={} averageDelta={}",
                            region, result.specsChanged(), result.ratingDelta().toPlainString(), result.averageDelta().toPlainString());
                } catch (ExecutionException e) {
                    log.error("Collection failed for region={}", region, e.getCause());
                }
            }
        } catch (InterruptedException e) {
            pending.keySet().forEach(future -> future.cancel(true));
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for regional spec score update", e);
        }
    }

    private RatingUpdateResults updateRegionSpecScore(Region region) {
        SeasonIndex index = seasonClient.fetchSeasonIndex(region);
        SeasonDetails currentSeason = seasonClient.fetchSeason(index.currentSeason().key().href());
        List<Integer> seasonPeriodIds = currentSeason.periods().stream().map(BlizzardIdReference::id).toList();

        // If there are no periods, there is no rating to update
        if (seasonPeriodIds.isEmpty()) {
            log.warn("No periods found for region={}, skipping spec score update", region);
            return new RatingUpdateResults(0, BigDecimal.ZERO);
        }

        Page<Character> characters = characterRepository.findAllByRegion(region, PageRequest.of(0, 500, Sort.by("id")));
        int specsChanged = 0;
        BigDecimal ratingDelta = BigDecimal.ZERO;
        while (true) {
            List<Long> characterIds = characters.getContent().stream().map(Character::getId).toList();
            RatingUpdateResults pageChanges =  updateService.updateCharacterSpecs(characterIds, seasonPeriodIds);
            specsChanged += pageChanges.specsChanged();
            ratingDelta = ratingDelta.add(pageChanges.ratingDelta());
            if (!characters.hasNext()) break;
            characters = characterRepository.findAllByRegion(region, characters.nextPageable());
        }

        return new RatingUpdateResults(specsChanged, ratingDelta);
    }






}
