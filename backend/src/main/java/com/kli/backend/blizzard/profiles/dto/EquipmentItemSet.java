package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

import java.util.List;

public record EquipmentItemSet(
        @JsonProperty("item_set")
        BlizzardNamedRef itemSet,
        @JsonProperty("items")
        List<EquipmentSetItem> items,
        @JsonProperty("effects")
        List<EquipmentSetEffect> effects,
        @JsonProperty("display_string")
        String displayString
) {}
