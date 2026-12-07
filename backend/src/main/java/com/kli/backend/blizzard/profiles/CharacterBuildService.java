package com.kli.backend.blizzard.profiles;

import com.kli.backend.blizzard.dto.BlizzardNamedRef;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.profiles.dto.CharacterProfile;
import com.kli.backend.blizzard.profiles.dto.CharacterSpecializations;
import com.kli.backend.blizzard.profiles.dto.ProfileSpecialization;
import com.kli.backend.blizzard.profiles.dto.TalentLoadout;
import com.kli.backend.blizzard.profiles.dto.CharacterEquipment;
import com.kli.backend.characters.RankedSpecEntry;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class CharacterBuildService {

    private final CharacterProfileClient client;

    public CharacterBuildService(CharacterProfileClient client) {
        this.client = client;
    }

    public Optional<BuildObservation> observeBuild(int expectedSpecId, RankedSpecEntry candidate) {
        Region region = Region.valueOf(candidate.region().toUpperCase(Locale.ROOT));
        CharacterProfile profile = client.fetchSummary(region, candidate.realm(), candidate.name());
        BlizzardNamedRef activeSpec = profile.activeSpec();
        if (activeSpec == null || activeSpec.id() != expectedSpecId) return Optional.empty();

        Optional<TalentLoadout> loadout = selectActiveLoadout(expectedSpecId, profile.specializations().href());
        if (loadout.isEmpty()) return Optional.empty();

        CharacterEquipment equipment = client.fetchEquipment(profile.equipment().href());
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

