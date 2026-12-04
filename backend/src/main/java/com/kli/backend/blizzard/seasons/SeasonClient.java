package com.kli.backend.blizzard.seasons;

import com.kli.backend.blizzard.BlizzardApiClient;
import com.kli.backend.blizzard.enums.Locale;
import com.kli.backend.blizzard.enums.Namespace;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.seasons.dto.SeasonDetails;
import com.kli.backend.blizzard.seasons.dto.SeasonIndex;
import org.springframework.stereotype.Component;

import java.net.URI;

@Component
public class SeasonClient {

    private final BlizzardApiClient api;

    public SeasonClient(BlizzardApiClient api) {
        this.api = api;
    }

    public SeasonIndex fetchSeasonIndex(Region region) {
        String path = "/data/wow/mythic-keystone/season/index";
        URI uri = api.buildUrl(path, region, Namespace.DYNAMIC, Locale.EN_GB);
        return fetchSeasonIndex(uri);
    }

    public SeasonIndex fetchSeasonIndex(URI uri) {
        return api.fetchFromBlizzard(uri, SeasonIndex.class);
    }

    public SeasonDetails fetchSeason(int seasonId, Region region) {
        String path = String.format("/data/wow/mythic-keystone/season/%d", seasonId);
        URI uri = api.buildUrl(path, region, Namespace.DYNAMIC, Locale.EN_GB);
        return fetchSeason(uri);
    }

    public SeasonDetails fetchSeason(URI uri) {
        return api.fetchFromBlizzard(uri, SeasonDetails.class);
    }

}
