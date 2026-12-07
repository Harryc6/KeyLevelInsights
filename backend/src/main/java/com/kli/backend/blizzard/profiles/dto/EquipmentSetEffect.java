package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record EquipmentSetEffect(
        @JsonProperty("display_string")
        String displayString,
        @JsonProperty("required_count")
        int requiredCount,
        @JsonProperty("is_active")
        Boolean isActive
) {}
