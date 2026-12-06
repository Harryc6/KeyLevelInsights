package com.kli.backend.blizzard.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BlizzardNamedRef(
        @JsonProperty("key")
        BlizzardHref key,
        @JsonProperty("name")
        String name,
        @JsonProperty("id")
        int id
) {
}
