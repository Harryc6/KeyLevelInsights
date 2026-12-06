package com.kli.backend.blizzard.specializations.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardIdRef;
import com.kli.backend.blizzard.dto.BlizzardLinks;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;
import com.kli.backend.blizzard.dto.BlizzardTypeRef;
import com.kli.backend.blizzard.enums.SpecRole;

public record SpecializationDetails(
        @JsonProperty("_links")
        BlizzardLinks _links,
        @JsonProperty("id")
        int id,
        @JsonProperty("playable_class")
        BlizzardNamedRef playableClass,
        @JsonProperty("name")
        String name,
        @JsonProperty("gender_description")
        GenderDescription genderDesc,
        @JsonProperty("media")
        BlizzardIdRef media,
        @JsonProperty("role")
        BlizzardTypeRef<SpecRole> role

) {
}
