package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ItemSellPrice(
        @JsonProperty("value")
        long value,
        @JsonProperty("display_strings")
        ItemPriceDisplayStrings displayStrings
) {}
