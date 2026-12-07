package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

public record ItemTransmog(
        @JsonProperty("item")
        BlizzardNamedRef item,
        @JsonProperty("display_string")
        String displayString,
        @JsonProperty("item_modified_appearance_id")
        Integer itemModifiedAppearanceId,
        @JsonProperty("second_item")
        BlizzardNamedRef secondItem,
        @JsonProperty("second_item_modified_appearance_id")
        Integer secondItemModifiedAppearanceId
) {}
