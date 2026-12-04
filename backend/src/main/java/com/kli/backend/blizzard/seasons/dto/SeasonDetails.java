package com.kli.backend.blizzard.seasons.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardIdReference;
import com.kli.backend.blizzard.dto.BlizzardLinks;

import java.time.Instant;
import java.util.List;

public record SeasonDetails(
        @JsonProperty("_links")
        BlizzardLinks links,
        @JsonProperty("id")
        int id,
        @JsonProperty("start_timestamp")
        @JsonFormat(without = JsonFormat.Feature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS)
        Instant seasonStart,
        @JsonProperty("end_timestamp")
        @JsonFormat(without = JsonFormat.Feature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS)
        Instant seasonEnd,
        @JsonProperty("periods")
        List<BlizzardIdReference> periods,
        @JsonProperty("season_name")
        String seasonName
) {
}
