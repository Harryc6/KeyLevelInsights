package com.kli.backend.blizzard.leaderboards.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

public record Affix(
        @JsonProperty("keystone_affix")
        BlizzardNamedRef affixInfo,
        @JsonProperty("starting_level")
        int startingLevel,
        @JsonProperty("max_level")
        Integer maxLevel
) {
}
