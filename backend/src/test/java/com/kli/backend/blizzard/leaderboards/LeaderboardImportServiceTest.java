package com.kli.backend.blizzard.leaderboards;

import com.kli.backend.blizzard.BlizzardApiClient;
import com.kli.backend.blizzard.dto.BlizzardHref;
import com.kli.backend.blizzard.dto.BlizzardIdReference;
import com.kli.backend.blizzard.dto.BlizzardNamedReference;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.leaderboards.dto.*;
import com.kli.backend.runs.Run;
import com.kli.backend.runs.RunRepository;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockMakers;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.HttpClientErrorException;

import java.net.URI;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Optional;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class LeaderboardImportServiceTest {
    private static final int DUNGEON = 249;
    private static final int PERIOD = 1089;
    private static final Instant COMPLETED = Instant.parse("2026-11-11T20:19:43.123Z");
    private static final Duration DURATION = Duration.of(1801995L, ChronoUnit.MILLIS);

    @Autowired
    private LeaderboardImportService importService;

    @Autowired
    private RunRepository runRepository;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private String realm;
    private final Set<String> fingerprints = new HashSet<>();

    @BeforeEach
    void isolateFixtureIdentities() {
        realm = "leaderboard-import-test-" + UUID.randomUUID();
    }

    // No test-level transaction: each call must commit or roll back through the service proxy.
    // Cleanup is restricted to this test's unique home realms and submitted run fingerprints.
    @AfterEach
    void removeFixtureRecords() {
        if (fingerprints.isEmpty()) return;
        new TransactionTemplate(transactionManager).executeWithoutResult(_ -> {
            Map<String, Object> parameters = parameters();
            jdbc.update("""
                    DELETE FROM run_participants WHERE run_id IN (
                        SELECT id FROM runs WHERE fingerprint IN (:fingerprints)
                    )
                    """, parameters);
            jdbc.update("DELETE FROM runs WHERE fingerprint IN (:fingerprints)", parameters);
            jdbc.update("""
                    DELETE FROM character_specs WHERE character_id IN (
                        SELECT id FROM characters WHERE realm IN (:realms)
                    )
                    """, parameters);
            jdbc.update("DELETE FROM characters WHERE realm IN (:realms)", parameters);
        });
    }

    @Test
    void persistsRunMeasurementsAndEveryMembersRealmRegionAndSpecialization() {
        DungeonGroup group = group(0, party());

        importGroups(Region.EU, group);

        Run run = storedRun(group, Region.EU);
        assertEquals(DUNGEON, run.getDungeon());
        assertEquals(PERIOD, run.getPeriod());
        assertEquals(20, run.getLevel());
        assertThat(run.getRating()).isEqualByComparingTo("488.3713");
        assertEquals(DURATION, run.getDuration());
        assertEquals(COMPLETED, run.getCompleted().toInstant());
        assertEquals(Region.EU, run.getRegion());
        assertCounts(1, 5, 5, 5);
        assertParty(run, group.members(), Region.EU);
    }

    @Test
    void reusesCharactersAndSpecsAcrossRunsButKeepsRunTimeSpecializationsSeparate() {
        DungeonGroup first = group(0, party());
        importGroups(Region.EU, first);
        List<Map<String, Object>> originalCharacters = snapshot().characters();
        List<Map<String, Object>> originalSpecs = snapshot().specs();

        List<GroupMember> switchedParty = new ArrayList<>(party());
        switchedParty.set(2, member("Мейронигодх", 103, 72));
        DungeonGroup second = group(1, switchedParty);
        DungeonGroup third = group(2, switchedParty);
        importGroups(Region.EU, second, third);

        DatabaseState after = snapshot();
        assertEquals(originalCharacters, after.characters());
        assertEquals(originalSpecs, after.specs().subList(0, originalSpecs.size()));
        assertCounts(3, 5, 6, 15);
        assertParty(storedRun(first, Region.EU), first.members(), Region.EU);
        assertParty(storedRun(second, Region.EU), second.members(), Region.EU);
        assertParty(storedRun(third, Region.EU), third.members(), Region.EU);
    }

    @Test
    void reportsOnlyTheNewRunAndSpecThenZeroAdditionsOnReplay() {
        importGroups(Region.EU, group(0, party()));

        List<GroupMember> switchedParty = new ArrayList<>(party());
        switchedParty.set(2, member("Мейронигодх", 103, 72));
        DungeonGroup newRun = group(1, switchedParty);

        assertEquals(new ImportResult(1, 0, 1, 0), importGroups(Region.EU, newRun));
        assertEquals(ImportResult.NONE, importGroups(Region.EU, newRun));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void skipsTheWholeGroupWithAMissingSpecButImportsItsCorrectedReplay(CapturedOutput output) {
        var valid = group(0, party());
        var correctedMembers = new ArrayList<>(party());
        var fourth = member("Returnedmember", 206, 72);
        correctedMembers.set(3, fourth);
        var corrected = group(1, correctedMembers);
        var incompleteMembers = new ArrayList<>(correctedMembers);
        incompleteMembers.set(3, new GroupMember(fourth.profile(), fourth.faction(), null));
        var incomplete = group(1, incompleteMembers);

        assertEquals(new ImportResult(1, 5, 5, 0), importGroups(Region.TW, incomplete, valid));
        assertCounts(1, 5, 5, 5);
        assertParty(storedRun(valid, Region.TW), valid.members(), Region.TW);
        assertThat(runRepository.findByFingerprint(RunFingerprint.generateFingerprint(incomplete, Region.TW, DUNGEON, PERIOD))).isEmpty();
        assertThat(output.getAll().lines().filter(line -> line.contains("Skipping group with missing specialization")))
                .singleElement().asString().contains("region=tw", "realm=1080", "dungeon=249", "period=1089", "rank=2", "level=20");

        assertEquals(new ImportResult(1, 1, 1, 0), importGroups(Region.TW, valid, corrected));
        assertCounts(2, 6, 6, 10);
        assertParty(storedRun(corrected, Region.TW), corrected.members(), Region.TW);
    }

    @Test
    void importsAnUnseenRunOnlyOnceWhenRepeatedInTheSameResponse() {
        DungeonGroup first = group(0, party());
        DungeonGroup reordered = group(0, first.members().reversed());

        ImportResult result = importGroups(Region.EU, first, reordered);

        assertEquals(new ImportResult(1, 5, 5, 0), result);
        assertCounts(1, 5, 5, 5);
        assertParty(storedRun(first, Region.EU), first.members(), Region.EU);
    }

    @Test
    void skipsRepeatedAndReorderedRunsWithoutSkippingLaterNewCompletions() {
        DungeonGroup first = group(0, party());
        importGroups(Region.EU, first);
        DatabaseState original = snapshot();

        importGroups(Region.EU, first);
        assertEquals(original, snapshot());

        DungeonGroup reordered = new DungeonGroup(
                99, first.duration(), first.completedTimestamp(), first.level(),
                first.members().reversed(), first.mythicRating());
        importGroups(Region.EU, reordered);
        assertEquals(original, snapshot());

        DungeonGroup next = group(1, party());
        importGroups(Region.EU, reordered, next);

        assertCounts(2, 5, 5, 10);
        assertEquals(original.runs().getFirst(), snapshot().runs().getFirst());
        assertParty(storedRun(next, Region.EU), next.members(), Region.EU);
    }

    @Test
    void sameNameOnTwoHomeRealmsStaysDistinctWhenOneCharacterSwitchesSpec() {
        var firstParty = new ArrayList<>(party());
        firstParty.set(3, member("Storm", 104, 262));
        firstParty.set(4, member("Storm", 105, 262, new Realm(null, 549, realm + "-other")));
        var first = group(0, firstParty);
        assertEquals(new ImportResult(1, 5, 5, 0), importGroups(Region.EU, first));

        // Both Storms now exist in PostgreSQL. Only the first one changes spec.
        var switchedParty = new ArrayList<>(firstParty);
        switchedParty.set(3, member("Storm", 104, 263));
        var second = group(1, switchedParty);
        var third = group(2, switchedParty);
        assertEquals(new ImportResult(2, 0, 1, 0), importGroups(Region.EU, second, third));

        assertCounts(3, 5, 6, 15);
        for (var run : List.of(first, second, third)) {
            assertParty(storedRun(run, Region.EU), run.members(), Region.EU);
        }
    }

    @Test
    void keepsMatchingCharacterAddressesInDifferentRegionsSeparate() {
        DungeonGroup group = group(0, party());
        importGroups(Region.EU, group);
        importGroups(Region.US, group);

        Run europeanRun = storedRun(group, Region.EU);
        Run americanRun = storedRun(group, Region.US);
        assertNotEquals(europeanRun.getId(), americanRun.getId());
        assertEquals(Region.EU, europeanRun.getRegion());
        assertEquals(Region.US, americanRun.getRegion());
        assertCounts(2, 10, 10, 10);
        assertParty(europeanRun, group.members(), Region.EU);
        assertParty(americanRun, group.members(), Region.US);
    }

    @Test
    void rollsBackAllNewRecordsOnFailureWithoutRemovingPreviouslyCommittedData() {
        DungeonGroup existing = group(0, party());
        importGroups(Region.EU, existing);
        DatabaseState before = snapshot();

        List<GroupMember> newcomers = List.of(
                member("Newtank", 201, 250),
                member("Newhealer", 202, 65),
                member("Newwarrior", 203, 71),
                member("Newstormone", 204, 262),
                member("Newstormtwo", 205, 262));
        DungeonGroup validNewRun = group(1, newcomers);
        List<GroupMember> malformedParty = new ArrayList<>(newcomers);
        // This member fails entity validation after a complete new run and its party were saved.
        malformedParty.set(4, member("", 206, 262));
        DungeonGroup malformedRun = group(2, malformedParty);

        assertThrows(ConstraintViolationException.class,
                () -> importGroups(Region.EU, validNewRun, malformedRun));

        // JDBC reads committed database state, not Hibernate's first-level cache.
        assertEquals(before, snapshot());
    }

    private List<GroupMember> party() {
        return List.of(
                member("Tankfixture", 101, 250),
                member("Healfixture", 102, 65),
                member("Мейронигодх", 103, 71),
                member("Firststorm", 104, 262),
                member("Secondstorm", 105, 262));
    }

    private GroupMember member(String name, long id, int spec) {
        return member(name, id, spec, new Realm(null, 1080, realm));
    }

    private GroupMember member(String name, long id, int spec, Realm homeRealm) {
        return new GroupMember(
                new CharacterProfile(name, id, homeRealm),
                new Faction("ALLIANCE"), new BlizzardIdReference(null, spec));
    }

    private DungeonGroup group(int sequence, List<GroupMember> members) {
        return new DungeonGroup(sequence + 1, Duration.ofMillis(1801995),
                COMPLETED.plusMillis(sequence), 20, members, new MythicRating(null, new BigDecimal("488.3713")));
    }

    @Test
    void historicalGapDoesNotHideAnEmptyBoardOrPreventAnotherDungeonsRunFromCommitting() {
        var client = mock(LeaderboardClient.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        var service = new LeaderboardCollectionService(client, importService);
        var group = group(0, party());
        fingerprints.add(RunFingerprint.generateFingerprint(group, Region.TW, DUNGEON, PERIOD));
        var empty = new LeaderboardDetails(null, null, PERIOD, null, null, null, List.of(), List.of(), 391, "Streets");
        var populated = new LeaderboardDetails(null, null, PERIOD, null, null, null, List.of(group), List.of(), DUNGEON, "Kings' Rest");
        when(client.fetchHistoricalLeaderboard(7130, 166, PERIOD, Region.TW)).thenReturn(Optional.empty());
        when(client.fetchHistoricalLeaderboard(7130, 391, PERIOD, Region.TW)).thenReturn(Optional.of(empty));
        when(client.fetchHistoricalLeaderboard(7130, DUNGEON, PERIOD, Region.TW)).thenReturn(Optional.of(populated));

        var result = service.backfillLeaderboards(List.of(166, 391, DUNGEON), 7130, Region.TW, PERIOD);

        assertEquals(new ImportResult(1, 5, 5, 1), result);
        assertParty(storedRun(group, Region.TW), group.members(), Region.TW);
    }

    @Test
    void missingAdvertisedBoardDoesNotHideAnEmptyBoardOrPreventAnotherDungeonsRunFromCommitting() {
        var api = mock(BlizzardApiClient.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        var service = new LeaderboardCollectionService(new LeaderboardClient(api), importService);
        var base = URI.create("https://tw.api.blizzard.com/data/wow/connected-realm/7130/mythic-leaderboard/");
        var indexUri = base.resolve("index?namespace=dynamic-tw");
        var entries = List.of(166, 391, DUNGEON).stream()
                .map(id -> new BlizzardNamedReference(new BlizzardHref(base.resolve(id + "/period/" + PERIOD + "?namespace=dynamic-tw")),
                        "Dungeon " + id, id)).toList();
        when(api.fetchFromBlizzard(indexUri, LeaderboardIndex.class)).thenReturn(new LeaderboardIndex(null, entries));
        var group = group(0, party());
        fingerprints.add(RunFingerprint.generateFingerprint(group, Region.TW, DUNGEON, PERIOD));
        var empty = new LeaderboardDetails(null, null, PERIOD, null, null, null, List.of(), List.of(), 391, "Streets");
        var populated = new LeaderboardDetails(null, null, PERIOD, null, null, null, List.of(group), List.of(), DUNGEON, "Kings' Rest");
        when(api.fetchFromBlizzard(entries.get(0).key().href(), LeaderboardDetails.class))
                .thenThrow(HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Not Found", HttpHeaders.EMPTY, null, null));
        when(api.fetchFromBlizzard(entries.get(1).key().href(), LeaderboardDetails.class)).thenReturn(empty);
        when(api.fetchFromBlizzard(entries.get(2).key().href(), LeaderboardDetails.class)).thenReturn(populated);

        var result = service.updateLeaderboards(indexUri, 7130, Region.TW);

        assertEquals(new ImportResult(1, 5, 5, 1), result);
        assertParty(storedRun(group, Region.TW), group.members(), Region.TW);
    }

    private ImportResult importGroups(Region region, DungeonGroup... groups) {
        for (DungeonGroup group : groups) {
            fingerprints.add(RunFingerprint.generateFingerprint(group, region, DUNGEON, PERIOD));
        }
        LeaderboardDetails leaderboard = new LeaderboardDetails(
                null, new MapInfo("Kings' Rest", 1762), PERIOD,
                Instant.parse("2026-11-11T04:00:00Z"), Instant.parse("2026-11-18T03:59:59Z"),
                null, List.of(groups), List.of(), DUNGEON, "Kings' Rest");
        return importService.importLeaderboard(leaderboard, 1080, region);
    }

    private Run storedRun(DungeonGroup group, Region region) {
        return runRepository.findByFingerprint(
                RunFingerprint.generateFingerprint(group, region, DUNGEON, PERIOD)).orElseThrow();
    }

    private void assertParty(Run run, List<GroupMember> members, Region region) {
        List<Participant> actual = jdbc.query("""
                SELECT c.name, c.realm, c.region, cs.spec
                FROM run_participants rp
                JOIN character_specs cs ON cs.id = rp.character_spec_id
                JOIN characters c ON c.id = cs.character_id
                WHERE rp.run_id = :runId
                """, Map.of("runId", run.getId()),
                (rs, _) -> new Participant(rs.getString("name"), rs.getString("realm"),
                        rs.getString("region"), rs.getInt("spec")));
        Set<Participant> expected = members.stream()
                .map(member -> new Participant(member.profile().name(), member.profile().realm().slug(),
                        region.toString(), member.spec().id()))
                .collect(Collectors.toSet());
        assertEquals(members.size(), actual.size());
        assertEquals(expected, new HashSet<>(actual));
    }

    private void assertCounts(int runs, int characters, int specs, int participants) {
        DatabaseState state = snapshot();
        assertEquals(runs, state.runs().size(), "runs");
        assertEquals(characters, state.characters().size(), "characters");
        assertEquals(specs, state.specs().size(), "character specializations");
        assertEquals(participants, state.participants().size(), "run participants");
    }

    private Map<String, Object> parameters() {
        return Map.of("realms", List.of(realm, realm + "-other"), "fingerprints", fingerprints);
    }

    private DatabaseState snapshot() {
        Map<String, Object> parameters = parameters();
        return new DatabaseState(
                jdbc.queryForList("SELECT * FROM runs WHERE fingerprint IN (:fingerprints) ORDER BY id", parameters),
                jdbc.queryForList("SELECT * FROM characters WHERE realm IN (:realms) ORDER BY id", parameters),
                jdbc.queryForList("""
                        SELECT cs.* FROM character_specs cs
                        JOIN characters c ON c.id = cs.character_id
                        WHERE c.realm IN (:realms) ORDER BY cs.id
                        """, parameters),
                jdbc.queryForList("""
                        SELECT rp.* FROM run_participants rp
                        JOIN runs r ON r.id = rp.run_id
                        WHERE r.fingerprint IN (:fingerprints) ORDER BY rp.id
                        """, parameters));
    }

    private record Participant(String name, String realm, String region, int spec) {}

    private record DatabaseState(List<Map<String, Object>> runs,
                                 List<Map<String, Object>> characters,
                                 List<Map<String, Object>> specs,
                                 List<Map<String, Object>> participants) {}
}
