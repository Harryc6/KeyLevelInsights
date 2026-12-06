package com.kli.backend.blizzard.leaderboards;

import com.kli.backend.blizzard.BlizzardApiClient;
import com.kli.backend.blizzard.enums.Locale;
import com.kli.backend.blizzard.enums.Namespace;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.leaderboards.dto.LeaderboardDetails;
import com.kli.backend.blizzard.leaderboards.dto.LeaderboardIndex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

import java.net.URI;
import java.util.Optional;

@Component
public class LeaderboardClient {
    private static final Logger log = LoggerFactory.getLogger(LeaderboardClient.class);

    private final BlizzardApiClient api;

    public LeaderboardClient(BlizzardApiClient api) {
        this.api = api;
    }

    public LeaderboardIndex fetchLeaderboardIndex(int realmId, Region region) {
        String path = String.format("/data/wow/connected-realm/%d/mythic-leaderboard/index", realmId);
        URI uri = api.buildUrl(path, region, Namespace.DYNAMIC, Locale.EN_GB);
        return fetchLeaderboardIndex(uri);
    }

    public LeaderboardIndex fetchLeaderboardIndex(URI uri) {
        return api.fetchFromBlizzard(uri, LeaderboardIndex.class);
    }

    public Optional<LeaderboardDetails> fetchHistoricalLeaderboard(int realmId, int dungeonId, int period, Region region) {
        String path = String.format("/data/wow/connected-realm/%d/mythic-leaderboard/%d/period/%d", realmId, dungeonId, period);
        URI uri = api.buildUrl(path, region, Namespace.DYNAMIC, Locale.EN_GB);
        return fetchLeaderboard(uri);
    }

    public Optional<LeaderboardDetails> fetchLeaderboard(URI uri) {
        try {
            return Optional.of(api.fetchFromBlizzard(uri, LeaderboardDetails.class));
        } catch (HttpClientErrorException.NotFound e) {
            log.debug("Leaderboard unavailable (404): {}", uri);
            return Optional.empty();
        }
    }

}
