package com.kli.backend.blizzard.connectedRealms.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardHref;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;
import com.kli.backend.blizzard.dto.BlizzardTypeRef;

public record RealmDetail(
        @JsonProperty("id")
        int id,
        @JsonProperty("region")
        BlizzardNamedRef regions,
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
        BlizzardTypeRef<String> type,
        @JsonProperty("is_tournament")
        boolean isTournament,
        @JsonProperty("slug")
        String slug
) {
}
