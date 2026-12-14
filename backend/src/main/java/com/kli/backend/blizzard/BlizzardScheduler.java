package com.kli.backend.blizzard;

import com.kli.backend.blizzard.connectedRealms.ConnectedRealmCollectionService;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.seasons.SeasonClient;
import com.kli.backend.builds.CharacterBuildRefreshCoordinator;
import com.kli.backend.characters.CharacterSpecScoreService;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Instant;

@Configuration
@EnableScheduling
public class BlizzardScheduler {

    private final ConnectedRealmCollectionService collectionService;

    private final CharacterSpecScoreService specService;

    private final CharacterBuildRefreshCoordinator coordinator;


    public BlizzardScheduler(ConnectedRealmCollectionService collectionService, CharacterSpecScoreService specService, CharacterBuildRefreshCoordinator coordinator) {
        this.collectionService = collectionService;
        this.specService = specService;
        this.coordinator = coordinator;
    }

    @Scheduled(cron = "${kli.dungeon.collection.cron:-}", zone = "UTC")
    public void dungeonRunImport() {
        collectionService.updateLeaderboards();
    }

    @Scheduled(cron = "${kli.spec.rating.cron:-}", zone = "UTC")
    public void specRatingUpdate() {
        specService.updateAllSpecRatings();

        int partitionCount = 4;
        long currentHour = Instant.now().getEpochSecond() / 3600;
        int partition = Math.floorMod(currentHour, partitionCount);

        coordinator.refreshSpecializations(partitionCount, partition);
    }

}
