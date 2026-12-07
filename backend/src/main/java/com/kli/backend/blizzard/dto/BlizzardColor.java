package com.kli.backend.blizzard.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

public record BlizzardColor(
        @JsonProperty("r")
        int red,
        @JsonProperty("g")
        int green,
        @JsonProperty("b")
        int blue,
        @JsonProperty("a")
        BigDecimal alpha
) {
}
