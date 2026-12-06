package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardHref;

public record NamedRealm(
        @JsonProperty("key")
        BlizzardHref key,
        @JsonProperty("id")
        int id,
        @JsonProperty("name")
        String name,
        @JsonProperty("slug")
        String slug
) {
}
