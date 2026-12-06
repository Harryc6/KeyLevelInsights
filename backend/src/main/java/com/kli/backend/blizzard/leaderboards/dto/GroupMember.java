package com.kli.backend.blizzard.leaderboards.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardIdRef;

public record GroupMember(
        @JsonProperty("profile")
        CharacterShortRef profile,
        @JsonProperty("faction")
        Faction faction,
        @JsonProperty("specialization")
        BlizzardIdRef spec
) {
}
