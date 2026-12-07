package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ItemCraftingStat(
        @JsonProperty("id")
        int id,
        @JsonProperty("type")
        String type,
        @JsonProperty("name")
        String name
) {}
