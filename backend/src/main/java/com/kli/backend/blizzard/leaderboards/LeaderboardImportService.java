package com.kli.backend.blizzard.leaderboards;

import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.leaderboards.dto.CharacterShortRef;
import com.kli.backend.blizzard.leaderboards.dto.DungeonGroup;
import com.kli.backend.blizzard.leaderboards.dto.GroupMember;
import com.kli.backend.blizzard.leaderboards.dto.LeaderboardDetails;
import com.kli.backend.characters.Character;
import com.kli.backend.characters.CharacterRepository;
import com.kli.backend.characters.CharacterSpec;
import com.kli.backend.characters.CharacterSpecRepository;
import com.kli.backend.runs.Run;
import com.kli.backend.runs.RunParticipant;
import com.kli.backend.runs.RunParticipantRepository;
import com.kli.backend.runs.RunRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.util.*;

@Service
public class LeaderboardImportService {

    private record CharacterKey(String realm, String name) {}
    private record SpecKey(long characterId, int specId) {}

    private static final Logger log = LoggerFactory.getLogger(LeaderboardImportService.class);

    private final RunRepository runRepository;

    private final CharacterRepository charRepository;

    private final CharacterSpecRepository specRepository;

    private final RunParticipantRepository participantRepository;

    public LeaderboardImportService(RunRepository runRepository, CharacterRepository charRepository, CharacterSpecRepository specRepository, RunParticipantRepository participantRepository) {
        this.runRepository = runRepository;
        this.charRepository = charRepository;
        this.specRepository = specRepository;
        this.participantRepository = participantRepository;
    }

    @Transactional
    public ImportResult importLeaderboard(LeaderboardDetails leaderboard, int realmId, Region region) {
        int dungeonId = leaderboard.dungeonId();
        int period = leaderboard.period();
        List<DungeonGroup> groups = leaderboard.groups();

        LinkedHashMap<String, DungeonGroup> runsToAdd = createPotentiallyExistingRunsMap(realmId, region, groups, dungeonId, period);
        if (runsToAdd.isEmpty()) return ImportResult.NONE;

        Map<String, Set<String>> namesByRealm = createNamesByRealmMap(runsToAdd);
        Map<CharacterKey, Character> characters = createCharactersMap(region, namesByRealm);
        Map<SpecKey, CharacterSpec> specs = createSpecsMap(characters);

        return importRuns(region, runsToAdd, dungeonId, period, characters, specs);
    }

    private LinkedHashMap<String, DungeonGroup> createPotentiallyExistingRunsMap(int realmId, Region region, List<DungeonGroup> groups, int dungeonId, int period) {
        LinkedHashMap<String, DungeonGroup> potentiallyExistingRuns = new LinkedHashMap<>();
        for (DungeonGroup group : groups) {
            if (group.members().stream().anyMatch(member -> member.spec() == null)) {
                log.warn("Skipping group with missing specialization: region={} realm={} dungeon={} period={} rank={} level={}",
                        region, realmId, dungeonId, period, group.rank(), group.level());
                continue;
            }

            String fingerprint = RunFingerprint.generateFingerprint(group, region, dungeonId, period);
            potentiallyExistingRuns.putIfAbsent(fingerprint, group);
        }
        Set<String> existingFingerprints = runRepository.findAllByFingerprintIn(potentiallyExistingRuns.keySet());
        for (String fingerprint : existingFingerprints) potentiallyExistingRuns.remove(fingerprint);
        return potentiallyExistingRuns;
    }

    private Map<SpecKey, CharacterSpec> createSpecsMap(Map<CharacterKey, Character> characters) {
        Map<SpecKey, CharacterSpec> specs = new HashMap<>();
        if (!characters.isEmpty()) {
            for (CharacterSpec spec : specRepository.findAllByCharacterIn(characters.values())) {
                specs.put(new SpecKey(spec.getCharacter().getId(), spec.getSpec()), spec);
            }
        }
        return specs;
    }

    private Map<CharacterKey, Character> createCharactersMap(Region region, Map<String, Set<String>> namesByRealm) {
        Map<CharacterKey, Character> characters = new HashMap<>();
        for (Map.Entry<String, Set<String>> entry : namesByRealm.entrySet()) {
            for (Character character : charRepository.findAllByRegionAndRealmAndNameIn(region, entry.getKey(), entry.getValue())) {
                characters.put(new CharacterKey(character.getRealm(), character.getName()), character);
            }
        }
        return characters;
    }

    private static Map<String, Set<String>> createNamesByRealmMap(LinkedHashMap<String, DungeonGroup> potentiallyExistingRuns) {
        Map<String, Set<String>> namesByRealm = new HashMap<>();
        for (DungeonGroup group : potentiallyExistingRuns.values()) {
            for (var member : group.members()) {
                var profile = member.profile();
                namesByRealm.computeIfAbsent(profile.realm().slug(), ignored -> new HashSet<>()).add(profile.name());
            }
        }
        return namesByRealm;
    }

    private ImportResult importRuns(Region region, LinkedHashMap<String, DungeonGroup> runsToAdd, int dungeonId, int period,
                                    Map<CharacterKey, Character> characters, Map<SpecKey, CharacterSpec> specs) {
        int addedRunCount = 0;
        int addedSpecCount = 0;
        int addedCharCount = 0;

        for (Map.Entry<String, DungeonGroup> entry : runsToAdd.entrySet()) {
            DungeonGroup group = entry.getValue();
            String runFingerprint = entry.getKey();
            Run run = runRepository.save(new Run(
                    dungeonId,
                    group.level(),
                    period,
                    group.mythicRating().rating(),
                    group.duration(),
                    region,
                    group.completedTimestamp().atOffset(ZoneOffset.UTC),
                    runFingerprint
            ));
            addedRunCount++;

            for (GroupMember member : group.members()) {
                CharacterShortRef profile = member.profile();
                CharacterKey key = new CharacterKey(profile.realm().slug(), profile.name());
                Character character = characters.get(key);
                if (character == null) {
                    character = charRepository.save(new Character(key.name(), key.realm(), region));
                    characters.put(key, character);
                    addedCharCount++;
                }

                SpecKey specKey = new SpecKey(character.getId(), member.spec().id());
                CharacterSpec spec = specs.get(specKey);
                if (spec == null) {
                    spec = specRepository.save(new CharacterSpec(character, specKey.specId()));
                    specs.put(specKey, spec);
                    addedSpecCount++;
                }

                // No need to lookup, since run has just been created
                participantRepository.save(new RunParticipant(run, spec));
            }
        }
        return new ImportResult(addedRunCount, addedCharCount, addedSpecCount, 0);
    }

}
