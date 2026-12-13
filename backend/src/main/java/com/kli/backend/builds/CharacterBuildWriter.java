package com.kli.backend.builds;

import com.kli.backend.blizzard.profiles.BuildObservation;
import com.kli.backend.blizzard.profiles.ObservedItem;
import com.kli.backend.characters.CharacterSpec;
import com.kli.backend.characters.CharacterSpecRepository;
import com.kli.backend.metadata.SeasonRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class CharacterBuildWriter {
    private final CharacterBuildRepository builds;

    private final CharacterSpecRepository specs;

    private final SeasonRepository seasons;

    public CharacterBuildWriter(CharacterBuildRepository builds, CharacterSpecRepository specs, SeasonRepository seasons) {
        this.builds = builds;
        this.specs = specs;
        this.seasons = seasons;
    }

    @Transactional
    public void store(int seasonId, BuildObservation observation) {
        CharacterSpec spec = specs.findByCharacter_IdAndSpec(observation.characterId(), observation.specId()).orElseThrow(() ->
                new IllegalStateException(String.format("No character-spec for character=%d spec=%d",observation.characterId(), observation.specId())));
        Map<String, Integer> itemsBySlot = observation.items().stream().collect(Collectors.toMap(ObservedItem::slot, ObservedItem::itemId));
        Optional<CharacterBuild> build = builds.findBySeason_IdAndCharacterSpec_Id(seasonId, spec.getId());
        if (build.isPresent()) {
            build.get().replaceObservation(observation.loadoutCode(), observation.observedAt(), itemsBySlot);
        } else {
            builds.save(new CharacterBuild(seasons.getReferenceById(seasonId), spec, observation.loadoutCode(), observation.observedAt(), itemsBySlot));
        }
    }
}
