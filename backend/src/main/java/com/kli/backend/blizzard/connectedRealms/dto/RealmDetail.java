package com.kli.backend.blizzard.connectedRealms.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardHref;
import com.kli.backend.blizzard.dto.BlizzardNamedReference;
import com.kli.backend.blizzard.dto.BlizzardTypeReference;

public record RealmDetail(
        @JsonProperty("id")
        int id,
        @JsonProperty("region")
        BlizzardNamedReference regions,
        @JsonProperty("connected_realm")
        BlizzardHref connectedRealmHref,
        @JsonProperty("name")
        String name,
        @JsonProperty("category")
        String category,
        @JsonProperty("locale")
        String locale,
        @JsonProperty("timezone")
        String timezone,
        @JsonProperty("type")
        BlizzardTypeReference<String> type,
        @JsonProperty("is_tournament")
        boolean isTournament,
        @JsonProperty("slug")
        String slug
) {
}
