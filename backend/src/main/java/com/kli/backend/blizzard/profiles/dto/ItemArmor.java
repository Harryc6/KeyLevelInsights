package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ItemArmor(
        @JsonProperty("value")
        int value,
        @JsonProperty("display")
        ItemDisplay display
) {}
