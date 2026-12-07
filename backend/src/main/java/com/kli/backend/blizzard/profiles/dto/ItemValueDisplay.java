package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

public record ItemValueDisplay(
        @JsonProperty("value")
        BigDecimal value,
        @JsonProperty("display_string")
        String displayString
) {}
