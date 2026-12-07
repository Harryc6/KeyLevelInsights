package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ItemWeapon(
        @JsonProperty("damage")
        ItemWeaponDamage damage,
        @JsonProperty("attack_speed")
        ItemValueDisplay attackSpeed,
        @JsonProperty("dps")
        ItemValueDisplay dps
) {}
