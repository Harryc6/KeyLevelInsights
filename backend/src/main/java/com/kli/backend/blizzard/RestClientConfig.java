package com.kli.backend.blizzard;

import com.kli.backend.blizzard.connectedRealms.ConnectedRealmCollectionService;
import com.kli.backend.blizzard.profiles.CharacterBuildService;
import com.kli.backend.builds.CharacterBuildRefreshCoordinator;
import com.kli.backend.characters.CharacterSpecRepository;
import com.kli.backend.characters.CharacterSpecScoreService;
import com.kli.backend.characters.RankedSpecEntry;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;
import org.springframework.security.oauth2.client.web.client.RequestAttributePrincipalResolver;
import org.springframework.web.client.RestClient;

import java.util.List;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient restClient(OAuth2AuthorizedClientManager authorizedClientManager) {
        OAuth2ClientHttpRequestInterceptor requestInterceptor = new OAuth2ClientHttpRequestInterceptor(authorizedClientManager);
        requestInterceptor.setPrincipalResolver(new RequestAttributePrincipalResolver());
        return RestClient.builder().requestInterceptor(requestInterceptor).build();
    }

    @Bean
    public OAuth2AuthorizedClientManager authorizedClientManager(
            ClientRegistrationRepository registrations,
            OAuth2AuthorizedClientService authorizedClients) {
        return new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, authorizedClients);
    }

    // TODO: Move start up runners to dedicated location
    @Bean
    @Profile("force-leaderboard-collection")
    public ApplicationRunner importCurrentLeaderboards(ConnectedRealmCollectionService collectionService) {
        return _ -> collectionService.updateLeaderboards();
    }

    @Bean
    @Profile("force-season-leaderboard-collection")
    public ApplicationRunner importFinishedRealmsLeaderboards(ConnectedRealmCollectionService collectionService) {
        return _ -> collectionService.updateSeasonLeaderboards(18);
    }

    @Bean
    @Profile("force-spec-rating-update")
    public ApplicationRunner updateAllSpecScores(CharacterSpecScoreService specScoreService) {
        return _ -> specScoreService.updateAllSpecRatings();
    }

    @Bean
    @Profile("check-one-character-build")
    public ApplicationRunner checkOneCharacterBuild(CharacterSpecRepository specs, CharacterBuildService builds) {
        return _ -> {
            int seasonId = 18; // Use only if the stored scores are for season 18.
            int specId = 270;  // Mistweaver

            RankedSpecEntry candidate = specs.findTopOnePercentBySpec(specId, List.of("eu")).stream().findFirst()
                    .orElseThrow(() -> new IllegalStateException("No scored EU Mistweaver candidate"));
            System.out.printf("Checking KLI character %d: %s-%s (%s), spec=%d%n",
                    candidate.characterId(), candidate.name(), candidate.realm(), candidate.region(), specId);
            builds.refreshBuild(seasonId, specId, candidate);
        };
    }

    @Bean
    @Order(20)
    @Profile("force-build-refresh")
    public ApplicationRunner updateAllBuilds(CharacterBuildRefreshCoordinator coordinator) {
        return _ -> {
            int seasonId = 18;
            coordinator.refreshSpecializations(seasonId, 4, 0);
        };
    }

}
