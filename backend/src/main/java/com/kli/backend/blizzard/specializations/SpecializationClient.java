package com.kli.backend.blizzard.specializations;

import com.kli.backend.blizzard.BlizzardApiClient;
import com.kli.backend.blizzard.enums.Locale;
import com.kli.backend.blizzard.enums.Namespace;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.specializations.dto.SpecializationDetails;
import com.kli.backend.blizzard.specializations.dto.SpecializationIndex;
import org.springframework.stereotype.Component;

import java.net.URI;

@Component
public class SpecializationClient {

    private final BlizzardApiClient api;

    public SpecializationClient(BlizzardApiClient api) {
        this.api = api;
    }

    public SpecializationIndex fetchSpecializationIndex() {
        String path = "/data/wow/playable-specialization/index";
        URI uri = api.buildUrl(path, Region.EU, Namespace.STATIC, Locale.EN_GB);
        return fetchSpecializationIndex(uri);
    }

    public SpecializationIndex fetchSpecializationIndex(URI uri) {
        return api.fetchFromBlizzard(uri, SpecializationIndex.class);
    }


    public SpecializationDetails fetchSpecialization(int specId) {
        String path = String.format("/data/wow/playable-specialization/%d", specId);
        URI uri = api.buildUrl(path, Region.EU, Namespace.STATIC, Locale.EN_GB);
        return fetchSpecialization(uri);
    }

    public SpecializationDetails fetchSpecialization(URI uri) {
        return api.fetchFromBlizzard(uri, SpecializationDetails.class);
    }


}
