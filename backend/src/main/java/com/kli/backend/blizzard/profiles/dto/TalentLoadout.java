package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;

import java.util.List;

public record TalentLoadout(
        @JsonProperty("is_active")
        boolean active,
        @JsonProperty("talent_loadout_code")
        String talentLoadoutCode,
        @JsonProperty("selected_class_talents")
        List<SelectedTalent> selectedClassTalents,
        @JsonProperty("selected_spec_talents")
        List<SelectedTalent> selectedSpecTalents,
        @JsonProperty("selected_hero_talents")
        List<SelectedTalent> selectedHeroTalents,
        @JsonProperty("selected_class_talent_tree")
        TalentTreeReference selectedClassTalentTree,
        @JsonProperty("selected_spec_talent_tree")
        TalentTreeReference selectedSpecTalentTree,
        @JsonProperty("selected_hero_talent_tree")
        BlizzardNamedRef selectedHeroTalentTree
) {}
