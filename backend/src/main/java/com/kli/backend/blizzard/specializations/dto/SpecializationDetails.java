package com.kli.backend.blizzard.specializations.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardIdReference;
import com.kli.backend.blizzard.dto.BlizzardLinks;
import com.kli.backend.blizzard.dto.BlizzardNamedReference;
import com.kli.backend.blizzard.dto.BlizzardTypeReference;
import com.kli.backend.blizzard.enums.SpecRole;

public record SpecializationDetails(
        @JsonProperty("_links")
        BlizzardLinks _links,
        @JsonProperty("id")
        int id,
        @JsonProperty("playable_class")
        BlizzardNamedReference playableClass,
        @JsonProperty("name")
        String name,
        @JsonProperty("gender_description")
        GenderDescription genderDesc,
        @JsonProperty("media")
        BlizzardIdReference media,
        @JsonProperty("role")
        BlizzardTypeReference<SpecRole> role

) {
}
