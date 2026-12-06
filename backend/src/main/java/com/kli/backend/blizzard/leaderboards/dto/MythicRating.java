package com.kli.backend.blizzard.leaderboards.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

public record MythicRating(
        @JsonProperty("color")
        BlizzardColor color,
        @JsonProperty("rating")
        BigDecimal rating
) {
}
