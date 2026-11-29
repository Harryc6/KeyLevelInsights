package com.kli.backend.blizzard.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BlizzardTypeReference<T>(
        @JsonProperty("type")
        T type,
        @JsonProperty("name")
        String name
) {
}
