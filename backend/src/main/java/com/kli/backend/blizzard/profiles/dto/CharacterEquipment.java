package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardLinks;

import java.util.List;

public record CharacterEquipment(
        @JsonProperty("_links")
        BlizzardLinks links,
        @JsonProperty("character")
        CharacterRef character,
        @JsonProperty("equipped_items")
        List<EquippedItem> equippedItems,
        @JsonProperty("equipped_item_sets")
        List<EquipmentItemSet> equippedItemSets
) {}
