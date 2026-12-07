package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardTypeRef;

public record ItemWeaponDamage(
        @JsonProperty("min_value")
        int minValue,
        @JsonProperty("max_value")
        int maxValue,
        @JsonProperty("damage_class")
        BlizzardTypeRef<String> damageClass,
        @JsonProperty("display_string")
        String displayString
) {}
