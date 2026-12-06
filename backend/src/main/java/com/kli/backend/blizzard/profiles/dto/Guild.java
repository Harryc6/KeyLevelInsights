package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardHref;
import com.kli.backend.blizzard.dto.BlizzardTypeRef;

public record Guild(
        @JsonProperty("key")
        BlizzardHref key,
        @JsonProperty("name")
        String name,
        @JsonProperty("id")
        int id,
        @JsonProperty("realm")
        NamedRealm realm,
        @JsonProperty("faction")
        BlizzardTypeRef<String> faction,
        @JsonProperty("slug")
        String slug
) {}
