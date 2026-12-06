package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

public record TalentTooltip(
        @JsonProperty("talent")
        BlizzardNamedRef talent,
        @JsonProperty("spell_tooltip")
        SpellTooltip spellTooltip
) {}
