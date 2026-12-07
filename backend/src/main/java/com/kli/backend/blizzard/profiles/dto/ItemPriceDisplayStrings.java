package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ItemPriceDisplayStrings(
        @JsonProperty("header")
        String header,
        @JsonProperty("gold")
        String gold,
        @JsonProperty("silver")
        String silver,
        @JsonProperty("copper")
        String copper
) {}
