package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardTypeRef;

public record ItemStat(
        @JsonProperty("type")
        BlizzardTypeRef<String> type,
        @JsonProperty("value")
        int value,
        @JsonProperty("is_negated")
        Boolean isNegated,
        @JsonProperty("is_equip_bonus")
        Boolean isEquipBonus,
        @JsonProperty("display")
        ItemDisplay display
) {}
