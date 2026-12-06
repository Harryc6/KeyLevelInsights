package com.kli.backend.blizzard;

import com.kli.backend.blizzard.connectedRealms.ConnectedRealmCollectionService;
import com.kli.backend.characters.CharacterSpecScoreService;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;
import org.springframework.security.oauth2.client.web.client.RequestAttributePrincipalResolver;
import org.springframework.web.client.RestClient;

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

}
