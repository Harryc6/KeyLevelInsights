package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

public record ItemEnchantment(
        @JsonProperty("display_string")
        String displayString,
        @JsonProperty("enchantment_id")
        int enchantmentId,
        @JsonProperty("enchantment_slot")
        EnchantmentSlot enchantmentSlot,
        @JsonProperty("source_item")
        BlizzardNamedRef sourceItem
) {}
