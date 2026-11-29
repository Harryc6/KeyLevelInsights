package com.kli.backend.blizzard.leaderboards.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardIdReference;

public record GroupMember(
        @JsonProperty("profile")
        CharacterProfile profile,
        @JsonProperty("faction")
        Faction faction,
        @JsonProperty("specialization")
        BlizzardIdReference spec
) {
}
