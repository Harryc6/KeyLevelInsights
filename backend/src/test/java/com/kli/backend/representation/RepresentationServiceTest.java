package com.kli.backend.representation;

import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.enums.SpecRole;
import com.kli.backend.blizzard.specializations.SpecializationCatalogue;
import com.kli.backend.characters.Character;
import com.kli.backend.characters.CharacterRepository;
import com.kli.backend.characters.CharacterSpec;
import com.kli.backend.characters.CharacterSpecRepository;
import com.kli.backend.runs.Run;
import com.kli.backend.runs.RunParticipant;
import com.kli.backend.runs.RunParticipantRepository;
import com.kli.backend.runs.RunRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockMakers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class RepresentationServiceTest {

    @Autowired
    private CharacterRepository characterRepository;

    @Autowired
    private CharacterSpecRepository characterSpecRepository;

    @Autowired
    private RunRepository runRepository;

    @Autowired
    private RunParticipantRepository runParticipantRepository;

    @Autowired
    private RepresentationService representationService;

    @PersistenceContext
    private EntityManager entityManager;

    private Long characterSpecId;

    @BeforeEach
    void generateData() {
        OffsetDateTime dateTime = OffsetDateTime.parse("2026-10-19T22:47:49.000Z");
        Duration duration = Duration.of(1933651L, ChronoUnit.MILLIS);
        Run run = new Run(16359, 20, 1088, new BigDecimal("480.9"), duration, Region.EU, dateTime, "ABCDEFG");
        Run savedRun = runRepository.save(run);
        Character character = new Character("Ekirn", "emerald-dream", Region.EU);
        Character savedCharacter = characterRepository.save(character);
        CharacterSpec characterSpec = new CharacterSpec(savedCharacter, 268);
        CharacterSpec savedSpec = characterSpecRepository.save(characterSpec);
        characterSpecId = savedSpec.getId();
        RunParticipant runParticipant = new RunParticipant(savedRun, savedSpec);
        runParticipantRepository.saveAndFlush(runParticipant);

        entityManager.clear();
    }

    @Test
    void returnsSpecCountsForRequestedPeriod() {
        PeriodSpecFrequency report = representationService.getSpecFrequencyByPeriodDungeonAndRole(1088, null, null);

        assertEquals(1088, report.period());
        assertEquals(1, report.keyLevelSpecFrequencies().size());
        assertEquals(20, report.keyLevelSpecFrequencies().getFirst().keyLevel());
        assertEquals(1, report.keyLevelSpecFrequencies().getFirst().specFrequencies().size());
        assertEquals(1, report.keyLevelSpecFrequencies().getFirst().specFrequencies().getFirst().count());
        assertEquals(268, report.keyLevelSpecFrequencies().getFirst().specFrequencies().getFirst().specId());
    }

    @Test
    void countsRepeatedAppearancesOfTheSameCharacterAcrossRuns() {
        CharacterSpec characterSpec = entityManager.getReference(CharacterSpec.class, characterSpecId);
        saveRun("representation-repeat-second", 20, 1088, characterSpec);
        saveRun("representation-repeat-third", 20, 1088, characterSpec);
        flushAndClear();

        PeriodSpecFrequency report = representationService.getSpecFrequencyByPeriodDungeonAndRole(1088, null, null);

        assertEquals(new PeriodSpecFrequency(1088, List.of(
                new KeyLevelSpecFrequency(20, List.of(new SpecFrequency(268, 3)))
        )), report);
    }

    @Test
    void groupsLevelsAndSpecializationsIncludingDuplicateSpecsWithinAParty() {
        CharacterSpec firstElemental = saveCharacterSpec("Stormone", 262);
        CharacterSpec secondElemental = saveCharacterSpec("Stormtwo", 262);
        CharacterSpec mistweaver = saveCharacterSpec("Mistfixture", 270);

        // Insert levels out of order to exercise the query ordering used by the service.
        saveRun("representation-level-22", 22, 1088, mistweaver, firstElemental);
        saveRun("representation-level-19", 19, 1088, mistweaver, secondElemental, firstElemental);
        flushAndClear();

        PeriodSpecFrequency report = representationService.getSpecFrequencyByPeriodDungeonAndRole(1088, null, null);

        assertEquals(new PeriodSpecFrequency(1088, List.of(
                new KeyLevelSpecFrequency(19, List.of(
                        new SpecFrequency(262, 2),
                        new SpecFrequency(270, 1)
                )),
                new KeyLevelSpecFrequency(20, List.of(new SpecFrequency(268, 1))),
                new KeyLevelSpecFrequency(22, List.of(
                        new SpecFrequency(262, 1),
                        new SpecFrequency(270, 1)
                ))
        )), report);
    }

    @Test
    void excludesAppearancesFromOtherPeriods() {
        CharacterSpec characterSpec = entityManager.getReference(CharacterSpec.class, characterSpecId);
        saveRun("representation-other-period", 20, 1089, characterSpec);
        flushAndClear();

        PeriodSpecFrequency report = representationService.getSpecFrequencyByPeriodDungeonAndRole(1088, null, null);

        assertEquals(new PeriodSpecFrequency(1088, List.of(
                new KeyLevelSpecFrequency(20, List.of(new SpecFrequency(268, 1)))
        )), report);
    }

    @Test
    void filtersAppearancesByDungeonWithinTheRequestedPeriod(
            @Autowired RepresentationController controller, @Autowired JsonMapper mapper) throws Exception {
        CharacterSpec spec = entityManager.getReference(CharacterSpec.class, characterSpecId);
        // The shared fixture already has one appearance at +20 in dungeon 16359 for period 1088.
        saveRunInDungeon("dungeon-filter-second", 250, 20, 1088, spec);
        saveRunInDungeon("dungeon-filter-third", 250, 20, 1088, spec);
        saveRunInDungeon("dungeon-filter-other-period", 250, 20, 1089, spec);
        flushAndClear();

        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        record Example(Integer dungeon, int expectedCount) {}
        for (var example : List.of(new Example(null, 3), new Example(16359, 1),
                new Example(250, 2), new Example(249, 0))) {
            var request = get("/api/representation").param("period", "1088");
            if (example.dungeon() != null) request.param("dungeon", example.dungeon().toString());
            byte[] response = mvc.perform(request).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsByteArray();

            List<KeyLevelSpecFrequency> levels = example.expectedCount() == 0 ? List.of() :
                    List.of(new KeyLevelSpecFrequency(20, List.of(new SpecFrequency(268, example.expectedCount()))));
            assertEquals(new PeriodSpecFrequency(1088, levels), mapper.readValue(response, PeriodSpecFrequency.class),
                    "dungeon=" + example.dungeon());
        }
    }

    static Stream<Arguments> healerReportCases() {
        return Stream.of(
                Arguments.of(null, List.of(new SpecFrequency(65, 2), new SpecFrequency(270, 1))),
                Arguments.of(16359, List.of(new SpecFrequency(65, 2))),
                Arguments.of(250, List.of(new SpecFrequency(270, 1))),
                Arguments.of(249, List.of()));
    }

    @ParameterizedTest(name = "Healer appearances in period 1088, dungeon={0}")
    @MethodSource("healerReportCases")
    void filtersHealerAppearancesByPeriodAndOptionalDungeon(Integer dungeon, List<SpecFrequency> expectedSpecs,
                                                            @Autowired JsonMapper mapper) throws Exception {
        // generateData() already adds a tank at +20 in dungeon 16359, period 1088.
        CharacterSpec holy = saveCharacterSpec("Holyfixture", 65);
        CharacterSpec mistweaver = saveCharacterSpec("Mistfixture", 270);
        saveRunInDungeon("role-holy-first", 16359, 20, 1088, holy);
        saveRunInDungeon("role-holy-second", 16359, 20, 1088, holy);
        saveRunInDungeon("role-mistweaver", 250, 20, 1088, mistweaver);
        saveRunInDungeon("role-holy-other-week", 16359, 20, 1089, holy);
        flushAndClear();

        var catalogue = mock(SpecializationCatalogue.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        when(catalogue.getSpecIds(SpecRole.HEALER)).thenReturn(List.of(65, 270));
        var controller = new RepresentationController(new RepresentationService(runParticipantRepository, catalogue));
        var request = get("/api/representation").param("period", "1088").param("role", "HEALER");
        if (dungeon != null) request.param("dungeon", dungeon.toString());
        byte[] response = MockMvcBuilders.standaloneSetup(controller).build()
                .perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();

        List<KeyLevelSpecFrequency> levels = expectedSpecs.isEmpty() ? List.of() :
                List.of(new KeyLevelSpecFrequency(20, expectedSpecs));
        assertEquals(new PeriodSpecFrequency(1088, levels), mapper.readValue(response, PeriodSpecFrequency.class));
    }

    @Test
    void distinguishesAnOmittedRoleFromARoleWithNoMatchingSpecializations() {
        var catalogue = mock(SpecializationCatalogue.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        when(catalogue.getSpecIds(SpecRole.HEALER)).thenReturn(List.of());
        var service = new RepresentationService(runParticipantRepository, catalogue);

        assertEquals(new PeriodSpecFrequency(1088, List.of(
                new KeyLevelSpecFrequency(20, List.of(new SpecFrequency(268, 1))))),
                service.getSpecFrequencyByPeriodDungeonAndRole(1088, 16359, null));
        assertEquals(new PeriodSpecFrequency(1088, List.of()),
                service.getSpecFrequencyByPeriodDungeonAndRole(1088, 16359, SpecRole.HEALER));
    }

    @Test
    void countsDistinctRunsByCompositionWithinTheRequestedPeriodAndKeyLevel() {
        var holy = saveCharacterSpec("Holyfixture", 65);
        var guardian = saveCharacterSpec("Bearfixture", 104);
        var elementalA = saveCharacterSpec("Stormone", 262);
        var elementalB = saveCharacterSpec("Stormtwo", 262);
        var destruction = saveCharacterSpec("Flamefixture", 267);
        var mistweaver = saveCharacterSpec("Mistfixture", 270);

        saveRun("composition-a", 18, 1088, holy, guardian, elementalA, elementalB, destruction);
        saveRun("composition-b", 18, 1088, destruction, elementalB, guardian, holy, elementalA);
        saveRun("composition-c", 18, 1088, holy, guardian, elementalA, destruction, mistweaver);
        saveRun("composition-other-period", 18, 1089, holy, guardian, elementalA, elementalB, destruction);
        saveRun("composition-other-level", 19, 1088, holy, guardian, elementalA, destruction, mistweaver);
        flushAndClear();

        var rows = runParticipantRepository.findCompositionFrequenciesByPeriodAndKeyLevelAndDungeon(1088, 18, null);

        assertEquals(2, rows.size());
        assertArrayEquals(new Integer[]{65, 104, 262, 262, 267}, rows.getFirst().composition());
        assertEquals(2L, rows.getFirst().runs());
        assertArrayEquals(new Integer[]{65, 104, 262, 267, 270}, rows.getLast().composition());
        assertEquals(1L, rows.getLast().runs());
    }

    @Test
    void breaksCompositionFrequencyTiesByHighestAverageRunScore() {
        var tank = saveCharacterSpec("Guardfixture", 104);
        var healer = saveCharacterSpec("Holyfixture", 65);
        var elemental = saveCharacterSpec("Stormfixture", 262);
        var destruction = saveCharacterSpec("Flamefixture", 267);
        var arms = saveCharacterSpec("Armsfixture", 71);
        var fury = saveCharacterSpec("Furyfixture", 72);

        // Arms has the best single run and sorts first by spec ID, but has a lower decimal average.
        saveScoredRun("arms-low", 249, 18, 1088, new BigDecimal("400.123456789012345678901"), tank, healer, elemental, destruction, arms);
        saveScoredRun("arms-high", 249, 18, 1088, new BigDecimal("500.123456789012345678901"), tank, healer, elemental, destruction, arms);
        saveScoredRun("fury-low", 249, 18, 1088, new BigDecimal("440.123456789012345678902"), tank, healer, elemental, destruction, fury);
        saveScoredRun("fury-high", 249, 18, 1088, new BigDecimal("460.123456789012345678902"), tank, healer, elemental, destruction, fury);
        flushAndClear();

        var rows = runParticipantRepository.findCompositionFrequenciesByPeriodAndKeyLevelAndDungeon(1088, 18, null);

        assertEquals(2, rows.size());
        assertEquals(2L, rows.getFirst().runs());
        assertEquals(2L, rows.getLast().runs());
        assertEquals(0, new BigDecimal("450.123456789012345678902").compareTo(rows.getFirst().averageRating()));
        assertEquals(0, new BigDecimal("450.123456789012345678901").compareTo(rows.getLast().averageRating()));
        assertArrayEquals(new Integer[]{65, 72, 104, 262, 267}, rows.getFirst().composition());
        assertArrayEquals(new Integer[]{65, 71, 104, 262, 267}, rows.getLast().composition());
    }

    @Test
    void returnsTopTenCompositionsWithTotalsForTheWholeDungeonSelection(
            @Autowired RepresentationController controller, @Autowired JsonMapper mapper) throws Exception {
        var holy = saveCharacterSpec("Holyfixture", 65);
        var guardian = saveCharacterSpec("Bearfixture", 104);
        var elementalA = saveCharacterSpec("Stormone", 262);
        var elementalB = saveCharacterSpec("Stormtwo", 262);
        // Spec 71 falls outside the overall top ten but must appear when filtering to dungeon 249.
        var fifthSpecs = List.of(70, 71, 72, 73, 102, 103, 105, 250, 251, 252, 253);
        var fraction = new BigDecimal("0.1234567890123456789");
        for (int i = 0; i < fifthSpecs.size(); i++) {
            var fifth = saveCharacterSpec("Fifth" + i, fifthSpecs.get(i));
            saveScoredRun("top-ten-" + i, i < 2 ? 249 : 250, 18, 1088, BigDecimal.valueOf(400 + i).add(fraction),
                    holy, guardian, elementalA, elementalB, fifth);
            if (i == 0) {
                saveScoredRun("top-ten-repeat", 250, 18, 1088, BigDecimal.valueOf(500).add(fraction), fifth, elementalB, elementalA, guardian, holy);
            }
        }
        flushAndClear();

        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        var route = "/api/representation/compositions";
        var all = mapper.readValue(mvc.perform(get(route).param("period", "1088").param("keyLevel", "18"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(), CompositionReport.class);
        assertEquals(12, all.totalRuns());
        assertEquals(11, all.distinctCompositions());
        assertEquals(10, all.compositions().size());
        assertCompositionEquals(new CompositionEntry(List.of(65, 70, 104, 262, 262), 2, new BigDecimal("450.1234567890123456789")), all.compositions().getFirst());
        assertCompositionEquals(new CompositionEntry(List.of(65, 72, 104, 262, 262), 1, new BigDecimal("402.1234567890123456789")), all.compositions().getLast());
        assertEquals(1088, all.period());
        assertEquals(18, all.keyLevel());
        Assertions.assertNull(all.dungeon());

        var selected = mapper.readValue(mvc.perform(get(route).param("period", "1088").param("keyLevel", "18")
                        .param("dungeon", "249"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(), CompositionReport.class);
        assertEquals(1088, selected.period());
        assertEquals(18, selected.keyLevel());
        assertEquals(249, selected.dungeon());
        assertEquals(2, selected.totalRuns());
        assertEquals(2, selected.distinctCompositions());
        assertEquals(2, selected.compositions().size());
        assertCompositionEquals(new CompositionEntry(List.of(65, 71, 104, 262, 262), 1, new BigDecimal("401.1234567890123456789")), selected.compositions().getFirst());
        assertCompositionEquals(new CompositionEntry(List.of(65, 70, 104, 262, 262), 1, new BigDecimal("400.1234567890123456789")), selected.compositions().getLast());

        var empty = mapper.readValue(mvc.perform(get(route).param("period", "1088").param("keyLevel", "18")
                        .param("dungeon", "399"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(), CompositionReport.class);
        assertEquals(new CompositionReport(1088, 18, 399, 0, 0, List.of()), empty);
    }

    @Test
    void returnsAnEmptyReportForAPeriodWithoutParticipants() {
        PeriodSpecFrequency report = representationService.getSpecFrequencyByPeriodDungeonAndRole(1089, null, null);

        assertEquals(new PeriodSpecFrequency(1089, List.of()), report);
    }

    private CharacterSpec saveCharacterSpec(String name, int spec) {
        Character character = characterRepository.save(new Character(name, "emerald-dream", Region.EU));
        return characterSpecRepository.save(new CharacterSpec(character, spec));
    }

    private void saveRun(String fingerprint, int level, int period, CharacterSpec... participants) {
        saveRunInDungeon(fingerprint, 16359, level, period, participants);
    }

    private void saveRunInDungeon(String fingerprint, int dungeon, int level, int period, CharacterSpec... participants) {
        saveScoredRun(fingerprint, dungeon, level, period, new BigDecimal("480.9"), participants);
    }

    private void saveScoredRun(String fingerprint, int dungeon, int level, int period, BigDecimal rating, CharacterSpec... participants) {
        OffsetDateTime completed = OffsetDateTime.parse("2026-10-19T22:47:49.000Z");
        Duration duration = Duration.of(1933651L, ChronoUnit.MILLIS);
        Run run = runRepository.save(new Run(
                dungeon, level, period, rating, duration, Region.EU, completed, fingerprint
        ));
        for (CharacterSpec participant : participants) {
            runParticipantRepository.save(new RunParticipant(run, participant));
        }
    }

    private static void assertCompositionEquals(CompositionEntry expected, CompositionEntry actual) {
        assertEquals(expected.specIds(), actual.specIds());
        assertEquals(expected.runs(), actual.runs());
        assertEquals(0, expected.averageRating().compareTo(actual.averageRating()));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
