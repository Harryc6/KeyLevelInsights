package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardHref;

public record TalentTreeReference(
        @JsonProperty("key")
        BlizzardHref key,
        @JsonProperty("name")
        String name
) {}
