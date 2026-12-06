package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

import java.util.List;

public record ProfileSpecialization(
        @JsonProperty("specialization")
        BlizzardNamedRef specialization,
        @JsonProperty("pvp_talent_slots")
        List<PvpTalentSlot> pvpTalentSlots,
        @JsonProperty("loadouts")
        List<TalentLoadout> loadouts
) {}
