package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

import java.util.List;

public record ItemClassRequirement(
        @JsonProperty("links")
        List<BlizzardNamedRef> links,
        @JsonProperty("display_string")
        String displayString
) {}
