package com.kli.backend.blizzard.profiles.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.kli.backend.blizzard.dto.BlizzardHref;
import com.kli.backend.blizzard.dto.BlizzardLinks;
import com.kli.backend.blizzard.dto.BlizzardNamedRef;
import com.kli.backend.blizzard.dto.BlizzardTypeRef;

import java.time.Instant;

public record CharacterProfile(
        @JsonProperty("_links")
        BlizzardLinks links,
        @JsonProperty("id")
        String id,
        @JsonProperty("name")
        String name,
        @JsonProperty("gender")
        BlizzardTypeRef<String> gender,
        @JsonProperty("faction")
        BlizzardTypeRef<String> faction,
        @JsonProperty("race")
        BlizzardNamedRef race,
        @JsonProperty("character_class")
        BlizzardNamedRef characterClass,
        @JsonProperty("active_spec")
        BlizzardNamedRef activeSpec,
        @JsonProperty("realm")
        NamedRealm realm,
        @JsonProperty("guild")
        Guild guild,
        @JsonProperty("level")
        int level,
        @JsonProperty("experience")
        int experience,
        @JsonProperty("achievement_points")
        int achievementPoints,
        @JsonProperty("achievements")
        BlizzardHref achievements,
        @JsonProperty("titles")
        BlizzardHref titles,
        @JsonProperty("pvp_summary")
        BlizzardHref pvpSummary,
        @JsonProperty("encounters")
        BlizzardHref encounters,
        @JsonProperty("media")
        BlizzardHref media,
        @JsonProperty("last_login_timestamp")
        @JsonFormat(without = JsonFormat.Feature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS)
        Instant lastLogin,
        @JsonProperty("average_item_level")
        int averageItemLevel,
        @JsonProperty("equipped_item_level")
        int equippedItemLevel,
        @JsonProperty("specializations")
        BlizzardHref specializations,
        @JsonProperty("statistics")
        BlizzardHref statistics,
        @JsonProperty("mythic_keystone_profile")
        BlizzardHref keystoneProfile,
        @JsonProperty("equipment")
        BlizzardHref equipment,
        @JsonProperty("appearance")
        BlizzardHref appearance,
        @JsonProperty("collections")
        BlizzardHref collections,
        @JsonProperty("reputations")
        BlizzardHref reputations,
        @JsonProperty("quests")
        BlizzardHref quests,
        @JsonProperty("achievements_statistics")
        BlizzardHref achievementsStatistics,
        @JsonProperty("professions")
        BlizzardHref professions,
        @JsonProperty("is_remix")
        boolean isRemix,
        @JsonProperty("name_search")
        String nameSearch
) {}
