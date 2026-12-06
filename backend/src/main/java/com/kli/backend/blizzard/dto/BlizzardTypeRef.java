package com.kli.backend.blizzard.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BlizzardTypeRef<T>(
        @JsonProperty("type")
        T type,
        @JsonProperty("name")
        String name
) {
}
