package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardColor;

public record ItemDisplay(
        @JsonProperty("display_string")
        String displayString,
        @JsonProperty("color")
        BlizzardColor color
) {}
