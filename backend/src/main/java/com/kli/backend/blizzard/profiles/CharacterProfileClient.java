package com.kli.backend.blizzard.profiles;

import com.kli.backend.blizzard.BlizzardApiClient;
import com.kli.backend.blizzard.enums.Locale;
import com.kli.backend.blizzard.enums.Namespace;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.profiles.dto.CharacterEquipment;
import com.kli.backend.blizzard.profiles.dto.CharacterProfile;
import com.kli.backend.blizzard.profiles.dto.CharacterSpecializations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.util.UriUtils;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Component
public class CharacterProfileClient {

    private static final Logger log = LoggerFactory.getLogger(CharacterProfileClient.class);

    private final BlizzardApiClient api;

    public CharacterProfileClient(BlizzardApiClient api) {
        this.api = api;
    }

    public Optional<CharacterProfile> fetchSummary(Region region, String realmSlug, String characterName) {
        URI uri = api.buildUrl(characterPath(realmSlug, characterName), region, Namespace.PROFILE, Locale.EN_GB);
        return fetchSummary(uri);
    }

    public Optional<CharacterProfile> fetchSummary(URI uri) {
        try {
            return Optional.of(api.fetchFromBlizzard(uri, CharacterProfile.class));
        } catch (HttpClientErrorException.NotFound e) {
            log.warn("Character profile unavailable (404): {}", uri);
            return Optional.empty();
        }
    }

    public CharacterSpecializations fetchSpecializations(Region region, String realmSlug, String characterName) {
        String path = characterPath(realmSlug, characterName) + "/specializations";
        URI uri = api.buildUrl(path, region, Namespace.PROFILE, Locale.EN_GB);
        return fetchSpecializations(uri);
    }

    public CharacterSpecializations fetchSpecializations(URI uri) {
        return api.fetchFromBlizzard(uri, CharacterSpecializations.class);
    }

    public CharacterEquipment fetchEquipment(URI uri) {
        return api.fetchFromBlizzard(uri, CharacterEquipment.class);
    }

    private static String characterPath(String realmSlug, String characterName) {
        return String.format("/profile/wow/character/%s/%s",
                UriUtils.encodePathSegment(realmSlug, StandardCharsets.UTF_8),
                UriUtils.encodePathSegment(characterName.toLowerCase(java.util.Locale.ROOT), StandardCharsets.UTF_8));
    }

}
