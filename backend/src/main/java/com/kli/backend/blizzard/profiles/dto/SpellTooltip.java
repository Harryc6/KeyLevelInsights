package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

public record SpellTooltip(
        @JsonProperty("spell")
        BlizzardNamedRef spell,
        @JsonProperty("description")
        String description,
        @JsonProperty("cast_time")
        String castTime,
        @JsonProperty("power_cost")
        String powerCost,
        @JsonProperty("range")
        String range,
        @JsonProperty("cooldown")
        String cooldown
) {}
