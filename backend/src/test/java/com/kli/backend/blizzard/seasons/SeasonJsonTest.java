package com.kli.backend.blizzard.seasons;

import com.kli.backend.blizzard.dto.BlizzardIdReference;
import com.kli.backend.blizzard.seasons.dto.SeasonDetails;
import com.kli.backend.blizzard.seasons.dto.SeasonIndex;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@JsonTest
class SeasonJsonTest {
    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void discoversTheCurrentSeasonAndReadsItsExplicitPeriodIds() throws IOException {
        // Representative snapshots, not a complete historical season calendar.
        var index = readFixture("season-index.json", SeasonIndex.class);
        var season = readFixture("season-details.json", SeasonDetails.class);
        var current = index.currentSeason();

        assertThat(current.id()).isEqualTo(18);
        assertThat(index.seasons()).contains(current);
        assertThat(current.key().href()).isEqualTo(URI.create(
                "https://eu.api.blizzard.com/data/wow/mythic-keystone/season/18?namespace=dynamic-eu"));
        assertThat(season.links().self().href()).isEqualTo(current.key().href());
        assertThat(season.id()).isEqualTo(current.id());
        assertThat(season.periods()).extracting(BlizzardIdReference::id).containsExactlyInAnyOrder(1076, 1077);
        assertThat(season.seasonStart()).isEqualTo(Instant.parse("2026-08-12T04:00:00Z"));
        assertThat(season.seasonEnd()).isNull();
    }

    private <T> T readFixture(String name, Class<T> type) throws IOException {
        try (var input = new ClassPathResource("blizzard/" + name).getInputStream()) {
            return jsonMapper.readValue(input, type);
        }
    }
}
