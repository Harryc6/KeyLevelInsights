package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

public record EquipmentSetItem(
        @JsonProperty("item")
        BlizzardNamedRef item,
        @JsonProperty("is_equipped")
        Boolean isEquipped
) {}
