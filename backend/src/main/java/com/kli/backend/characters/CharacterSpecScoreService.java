package com.kli.backend.characters;

import com.kli.backend.blizzard.DungeonCollectionProperties;
import com.kli.backend.blizzard.dto.BlizzardIdReference;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.seasons.SeasonClient;
import com.kli.backend.blizzard.seasons.dto.SeasonDetails;
import com.kli.backend.blizzard.seasons.dto.SeasonIndex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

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
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            ExecutorCompletionService<Void> completed = new ExecutorCompletionService<>(executor);
            Map<Future<Void>, Region> pending = new HashMap<>();

            for (Region region : properties.enabledRegions()) {
                Future<Void> ticket = completed.submit(() -> updateRegionSpecScore(region));
                pending.put(ticket, region);
            }

            processRegions(completed, pending);
        }
    }

    private void processRegions(ExecutorCompletionService<Void> completed, Map<Future<Void>, Region> pending) {
        try {
            while (!pending.isEmpty()) {
                var future = completed.take();
                Region region = pending.remove(future);
                try {
                    var result = future.get();
//                    log.info("Collection complete for region={}: runsAdded={} charactersAdded={} characterSpecsAdded={}",
//                            region, result.runsAdded(), result.charactersAdded(), result.characterSpecsAdded());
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

    private Void updateRegionSpecScore(Region region) {
        SeasonIndex index = seasonClient.fetchSeasonIndex(region);
        SeasonDetails currentSeason = seasonClient.fetchSeason(index.currentSeason().key().href());
        List<Integer> seasonPeriodIds = currentSeason.periods().stream().map(BlizzardIdReference::id).toList();

        // If there are no periods, there is no rating to update
        if (seasonPeriodIds.isEmpty()) {
            log.warn("No periods found for region={}, skipping spec score update", region);
            return null;
        }

        Page<Character> characters = characterRepository.findAllByRegion(region, PageRequest.of(0, 500, Sort.by("id")));
        while (true) {
            for (Character character : characters) {
                updateService.updateCharacterRating(character.getId(), seasonPeriodIds);
            }
            if (!characters.hasNext()) break;
            characters = characterRepository.findAllByRegion(region, characters.nextPageable());
        }

        return null; // TODO: give this a return object to see whats changed later?
    }






}
