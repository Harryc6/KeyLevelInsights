package com.kli.backend.blizzard.profiles;

import com.kli.backend.blizzard.dto.BlizzardNamedRef;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.profiles.dto.CharacterProfile;
import com.kli.backend.blizzard.profiles.dto.CharacterSpecializations;
import com.kli.backend.blizzard.profiles.dto.ProfileSpecialization;
import com.kli.backend.blizzard.profiles.dto.TalentLoadout;
import com.kli.backend.blizzard.profiles.dto.CharacterEquipment;
import com.kli.backend.builds.CharacterBuildWriter;
import com.kli.backend.characters.RankedSpecEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class CharacterBuildService {

    private static final Logger log = LoggerFactory.getLogger(CharacterBuildService.class);

    private final CharacterProfileClient client;

    private final CharacterBuildWriter writer;

    public CharacterBuildService(CharacterProfileClient client, CharacterBuildWriter writer) {
        this.client = client;
        this.writer = writer;
    }

    public void refreshBuild(int seasonId, int expectedSpecId, RankedSpecEntry candidate) {
        observeBuild(expectedSpecId, candidate).ifPresent(observation -> writer.store(seasonId, observation));
    }

    public Optional<BuildObservation> observeBuild(int expectedSpecId, RankedSpecEntry candidate) {
        Region region = Region.valueOf(candidate.region().toUpperCase(Locale.ROOT));
        Optional<CharacterProfile> summary = client.fetchSummary(region, candidate.realm(), candidate.name());
        if (summary.isEmpty()) return Optional.empty();

        CharacterProfile profile = summary.get();
        BlizzardNamedRef activeSpec = profile.activeSpec();
        if (activeSpec == null || activeSpec.id() != expectedSpecId) return Optional.empty();

        Optional<TalentLoadout> loadout = selectActiveLoadout(expectedSpecId, profile.specializations().href());
        if (loadout.isEmpty()) return Optional.empty();

        CharacterEquipment equipment = client.fetchEquipment(profile.equipment().href());

        if (equipment.equippedItems() == null || equipment.equippedItems().isEmpty()) {
            log.warn("Character has no equipment available: {}", profile.equipment().href());
            return Optional.empty();
        }

        List<ObservedItem> items = equipment.equippedItems().stream().map(entry ->
                new ObservedItem(entry.slot().type(), entry.item().id())).toList();
        return Optional.of(new BuildObservation(candidate.characterId(), expectedSpecId,
                loadout.get().talentLoadoutCode(), items, Instant.now()));
    }

    private Optional<TalentLoadout> selectActiveLoadout(int expectedSpecId, URI specUri) {
        CharacterSpecializations profile = client.fetchSpecializations(specUri);
        BlizzardNamedRef activeSpec = profile.activeSpecialization();
        if (activeSpec == null || activeSpec.id() != expectedSpecId) return Optional.empty();

        for (ProfileSpecialization section : profile.specializations()) {
            if (section.specialization().id() == expectedSpecId) {
                return section.loadouts().stream().filter(TalentLoadout::active).findFirst();
            }
        }
        return Optional.empty();
    }

}

