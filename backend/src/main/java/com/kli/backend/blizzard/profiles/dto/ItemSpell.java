package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardColor;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

public record ItemSpell(
        @JsonProperty("spell")
        BlizzardNamedRef spell,
        @JsonProperty("description")
        String description,
        @JsonProperty("display_color")
        BlizzardColor displayColor
) {}
