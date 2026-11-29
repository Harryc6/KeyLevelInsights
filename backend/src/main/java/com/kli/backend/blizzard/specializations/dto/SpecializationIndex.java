package com.kli.backend.blizzard.specializations.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardLinks;
import com.kli.backend.blizzard.dto.BlizzardNamedReference;

import java.util.List;

public record SpecializationIndex(
        @JsonProperty("_links")
        BlizzardLinks links,
        @JsonProperty("character_specializations")
        List<BlizzardNamedReference> specializations,
        @JsonProperty("pet_specializations")
        List<BlizzardNamedReference> petSpecializations
) {
}
