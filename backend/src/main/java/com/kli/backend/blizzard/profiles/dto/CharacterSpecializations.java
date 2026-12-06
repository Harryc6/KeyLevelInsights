package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardLinks;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

import java.util.List;

public record CharacterSpecializations(
        @JsonProperty("_links")
        BlizzardLinks links,
        @JsonProperty("character")
        CharacterRef character,
        @JsonProperty("specializations")
        List<ProfileSpecialization> specializations,
        @JsonProperty("active_specialization")
        BlizzardNamedRef activeSpecialization,
        @JsonProperty("active_hero_talent_tree")
        BlizzardNamedRef activeHeroTalentTree
) {}

