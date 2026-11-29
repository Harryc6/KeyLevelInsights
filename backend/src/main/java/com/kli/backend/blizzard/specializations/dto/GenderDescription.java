package com.kli.backend.blizzard.specializations.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record GenderDescription(@JsonProperty("male") String male, @JsonProperty("female") String female) {
}
