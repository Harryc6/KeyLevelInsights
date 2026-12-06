package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SelectedTalent(
        @JsonProperty("id")
        int id,
        @JsonProperty("rank")
        int rank,
        @JsonProperty("default_points")
        Integer defaultPoints,
        @JsonProperty("tooltip")
        TalentTooltip tooltip
) {}
