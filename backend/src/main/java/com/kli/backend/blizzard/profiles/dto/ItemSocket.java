package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardIdRef;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;
import com.kli.backend.blizzard.dto.BlizzardTypeRef;

public record ItemSocket(
        @JsonProperty("socket_type")
        BlizzardTypeRef<String> socketType,
        @JsonProperty("item")
        BlizzardNamedRef item,
        @JsonProperty("media")
        BlizzardIdRef media,
        @JsonProperty("display_string")
        String displayString
) {}
