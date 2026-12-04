package com.kli.backend.blizzard;

import com.kli.backend.blizzard.connectedRealms.ConnectedRealmCollectionService;
import com.kli.backend.characters.CharacterSpecScoreService;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@EnableScheduling
public class BlizzardSchedular {

    private final ConnectedRealmCollectionService collectionService;

    private final CharacterSpecScoreService specService;

    public BlizzardSchedular(ConnectedRealmCollectionService collectionService, CharacterSpecScoreService specService) {
        this.collectionService = collectionService;
        this.specService = specService;
    }

    @Scheduled(cron = "${kli.dungeon.collection.cron:-}", zone = "UTC")
    public void dungeonRunImport() {
        collectionService.updateAllLeaderboards();
    }

    @Scheduled(cron = "${kli.spec.rating.cron:-}", zone = "UTC")
    public void specRatingUpdate() {
        specService.updateAllSpecRatings();
    }

}
