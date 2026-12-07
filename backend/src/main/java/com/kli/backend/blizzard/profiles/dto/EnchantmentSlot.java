package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record EnchantmentSlot(
        @JsonProperty("id")
        int id,
        @JsonProperty("type")
        String type
) {}
