package com.kli.backend.builds;

import com.kli.backend.blizzard.DungeonCollectionProperties;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.profiles.CharacterBuildService;
import com.kli.backend.blizzard.specializations.SpecializationCatalogue;
import com.kli.backend.blizzard.specializations.dto.SpecializationDetails;
import com.kli.backend.characters.CharacterSpecRepository;
import com.kli.backend.characters.RankedSpecEntry;
import org.apache.commons.lang3.time.DurationFormatUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class CharacterBuildRefreshCoordinator {

    private static final Logger log = LoggerFactory.getLogger(CharacterBuildRefreshCoordinator.class);

    private final CharacterSpecRepository specs;

    private final CharacterBuildService builds;

    private final List<Region> regionCodes;

    private final SpecializationCatalogue specCatalogue;

    public CharacterBuildRefreshCoordinator(CharacterSpecRepository specs, CharacterBuildService builds, DungeonCollectionProperties properties, SpecializationCatalogue specCatalogue) {
        this.specs = specs;
        this.builds = builds;
        this.regionCodes = properties.enabledRegions().stream().toList();
        this.specCatalogue = specCatalogue;
    }

    public void refreshSpecializations(int seasonId) {
        Instant start = Instant.now();
        List<SpecializationDetails> specs = specCatalogue.getSpecs();
        for (SpecializationDetails spec : specs) {
            refreshSpecialization(seasonId, spec.id());
        }
        log.info("Finished build refresh: season={} specs={} time={}", seasonId, specs.size(),
                DurationFormatUtils.formatDurationHMS(Duration.between(start, Instant.now()).toMillis()));
    }

    /** Call after ratings for the supplied season have been calculated across all enabled regions. */
    public void refreshSpecialization(int seasonId, int specId) {
        Instant start = Instant.now();
        List<RankedSpecEntry> candidates = specs.findTopOnePercentBySpec(specId, regionCodes.stream().map(Region::toString).toList());
        log.info("Starting build refresh: season={} spec={} regions={} candidates={}", seasonId, specId, regionCodes, candidates.size());
        for (RankedSpecEntry candidate : candidates) {
            builds.refreshBuild(seasonId, specId, candidate);
        }
        log.info("Finished build refresh: season={} spec={} candidates={} time={}", seasonId, specId, candidates.size(),
                DurationFormatUtils.formatDurationHMS(Duration.between(start, Instant.now()).toMillis()));
    }

}
