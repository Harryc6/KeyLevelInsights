package com.kli.backend.blizzard.seasons.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardIdReference;
import com.kli.backend.blizzard.dto.BlizzardLinks;

import java.util.List;

public record SeasonIndex(
        @JsonProperty("_links")
        BlizzardLinks links,
        @JsonProperty("seasons")
        List<BlizzardIdReference> seasons,
        @JsonProperty("current_season")
        BlizzardIdReference currentSeason
) {
}
