package com.kli.backend.blizzard.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BlizzardIdRef(
        @JsonProperty("key")
        BlizzardHref key,
        @JsonProperty("id")
        int id
) {
}
