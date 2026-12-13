package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardIdRef;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;
import com.kli.backend.blizzard.dto.BlizzardTypeRef;

import java.util.List;

public record EquippedItem(
        @JsonProperty("item")
        BlizzardIdRef item,
        @JsonProperty("enchantments")
        List<ItemEnchantment> enchantments,
        @JsonProperty("slot")
        BlizzardTypeRef<String> slot,
        @JsonProperty("quantity")
        int quantity,
        @JsonProperty("context")
        Integer context,
        @JsonProperty("bonus_list")
        List<Integer> bonusList,
        @JsonProperty("quality")
        BlizzardTypeRef<String> quality,
        @JsonProperty("name")
        String name,
        @JsonProperty("modified_appearance_id")
        Integer modifiedAppearanceId,
        @JsonProperty("media")
        BlizzardIdRef media,
        @JsonProperty("item_class")
        BlizzardNamedRef itemClass,
        @JsonProperty("item_subclass")
        BlizzardNamedRef itemSubclass,
        @JsonProperty("inventory_type")
        BlizzardTypeRef<String> inventoryType,
        @JsonProperty("binding")
        BlizzardTypeRef<String> binding,
        @JsonProperty("armor")
        ItemArmor armor,
        @JsonProperty("stats")
        List<ItemStat> stats,
        @JsonProperty("spells")
        List<ItemSpell> spells,
        @JsonProperty("sell_price")
        ItemSellPrice sellPrice,
        @JsonProperty("requirements")
        ItemRequirements requirements,
        @JsonProperty("set")
        EquipmentItemSet set,
        @JsonProperty("level")
        ItemValueDisplay level,
        @JsonProperty("transmog")
        ItemTransmog transmog,
        @JsonProperty("durability")
        ItemValueDisplay durability,
        @JsonProperty("name_description")
        ItemDisplay nameDescription,
        @JsonProperty("description")
        String description,
        @JsonProperty("is_subclass_hidden")
        Boolean isSubclassHidden,
        @JsonProperty("unique_equipped")
        String uniqueEquipped,
        @JsonProperty("sockets")
        List<ItemSocket> sockets,
        @JsonProperty("modified_crafting_stat")
        List<ItemCraftingStat> modifiedCraftingStat,
        @JsonProperty("limit_category")
        String limitCategory,
        @JsonProperty("weapon")
        ItemWeapon weapon
) {}
