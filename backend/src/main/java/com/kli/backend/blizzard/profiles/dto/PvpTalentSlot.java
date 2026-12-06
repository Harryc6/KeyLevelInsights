package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PvpTalentSlot(
        @JsonProperty("selected")
        TalentTooltip selected,
        @JsonProperty("slot_number")
        int slotNumber
) {}
