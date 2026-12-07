package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ItemRequirements(
        @JsonProperty("level")
        ItemValueDisplay level,
        @JsonProperty("playable_classes")
        ItemClassRequirement playableClasses
) {}
