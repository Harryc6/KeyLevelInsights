package com.kli.backend.blizzard.profiles;

import com.kli.backend.blizzard.BlizzardApiClient;
import com.kli.backend.blizzard.BlizzardRequestLimiter;
import com.kli.backend.blizzard.DungeonCollectionProperties;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.seasons.SeasonClient;
import com.kli.backend.blizzard.specializations.SpecializationCatalogue;
import com.kli.backend.builds.CharacterBuildRefreshCoordinator;
import com.kli.backend.builds.CharacterBuildWriter;
import com.kli.backend.characters.CharacterSpecRepository;
import com.kli.backend.characters.RankedSpecEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockMakers;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CharacterBuildServiceTest {
    private static final int SEASON_ID = 17;
    private static final int MISTWEAVER = 270;
    private static final String ROOT = "https://eu.api.blizzard.com/profile/wow/character/emerald-dream/ekirn";
    private static final String QUERY = "?namespace=profile-eu&locale=en_GB";
    private static final RankedSpecEntry CANDIDATE = new RankedSpecEntry(42, "Ekirn", "emerald-dream", "eu", BigDecimal.TEN, 1, 100);

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
    private final CharacterBuildWriter writer = mock(CharacterBuildWriter.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final CharacterBuildService service = new CharacterBuildService(
            new CharacterProfileClient(new BlizzardApiClient(builder.build(), new BlizzardRequestLimiter())), writer);

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void missingSummaryLogsEncodedUriAndOnlyStoresTheAvailableCandidate(CapturedOutput output) {
        var missing = new RankedSpecEntry(41, "Éowyn", "khadgar", "eu", BigDecimal.TEN, 1, 100);
        var specs = mock(CharacterSpecRepository.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        when(specs.findTopOnePercentBySpec(MISTWEAVER, List.of("eu"), 1, 0)).thenReturn(List.of(missing, CANDIDATE));
        var coordinator = new CharacterBuildRefreshCoordinator(specs, service,
                new DungeonCollectionProperties(Set.of(Region.EU)),
                mock(SpecializationCatalogue.class, withSettings().mockMaker(MockMakers.SUBCLASS)),
                mock(SeasonClient.class, withSettings().mockMaker(MockMakers.SUBCLASS)));
        String missingUri = "https://eu.api.blizzard.com/profile/wow/character/khadgar/%C3%A9owyn" + QUERY;
        server.expect(requestTo(missingUri)).andRespond(withStatus(HttpStatus.NOT_FOUND));
        expectSummary(MISTWEAVER);
        expectDetails(MISTWEAVER);
        server.expect(requestTo(ROOT + "/equipment" + QUERY))
                .andRespond(withSuccess(new ClassPathResource("blizzard/character-equipment.json"), MediaType.APPLICATION_JSON));

        coordinator.refreshSpecialization(SEASON_ID, MISTWEAVER);

        assertThat(output.getAll()).contains("404", missingUri);
        var observation = ArgumentCaptor.forClass(BuildObservation.class);
        verify(writer, only()).store(eq(SEASON_ID), observation.capture());
        assertThat(observation.getValue().characterId()).isEqualTo(CANDIDATE.characterId());
        server.verify();
    }

    @Test
    void unauthorizedSummaryPropagatesWithoutReplacingTheStoredBuild() {
        server.expect(requestTo(ROOT + QUERY)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThrows(HttpClientErrorException.Unauthorized.class,
                () -> service.refreshBuild(SEASON_ID, MISTWEAVER, CANDIDATE));
        verifyNoInteractions(writer);
        server.verify();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = 268)
    void unknownOrOffSpecSummaryDoesNotFetchLoadouts(Integer summarySpec) {
        expectSummary(summarySpec);
        service.refreshBuild(SEASON_ID, MISTWEAVER, CANDIDATE);
        verifyNoInteractions(writer);
        server.verify();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = 268)
    void unknownOrChangedDetailSpecRejectsEvenAnActiveSavedMistweaverLoadout(Integer detailSpec) {
        expectSummary(MISTWEAVER);
        expectDetails(detailSpec);
        service.refreshBuild(SEASON_ID, MISTWEAVER, CANDIDATE);
        verifyNoInteractions(writer);
        server.verify();
    }

    @Test
    void matchingReadsStoreTheSelectedLoadoutAndBothEquippedTrinketsForTheSuppliedSeason() {
        expectSummary(MISTWEAVER);
        expectDetails(MISTWEAVER);
        server.expect(requestTo(ROOT + "/equipment" + QUERY)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(new ClassPathResource("blizzard/character-equipment.json"), MediaType.APPLICATION_JSON));
        service.refreshBuild(SEASON_ID, MISTWEAVER, CANDIDATE);

        var captured = ArgumentCaptor.forClass(BuildObservation.class);
        verify(writer, only()).store(eq(SEASON_ID), captured.capture());
        var observation = captured.getValue();
        assertThat(observation.characterId()).isEqualTo(CANDIDATE.characterId());
        assertThat(observation.specId()).isEqualTo(MISTWEAVER);
        assertThat(observation.loadoutCode()).isEqualTo("selected");
        assertThat(observation.items()).contains(new ObservedItem("TRINKET_1", 270164), new ObservedItem("TRINKET_2", 281215));
        assertThat(observation.observedAt()).isNotNull();
        server.verify();
    }

    @Test
    void missingItemContextDoesNotDropEquipmentFromTheStoredObservation() {
        expectSummary(MISTWEAVER);
        expectDetails(MISTWEAVER);
        server.expect(requestTo(ROOT + "/equipment" + QUERY))
                .andRespond(withSuccess(new ClassPathResource("blizzard/equipment-missing-context.json"), MediaType.APPLICATION_JSON));

        service.refreshBuild(SEASON_ID, MISTWEAVER, CANDIDATE);

        var observation = ArgumentCaptor.forClass(BuildObservation.class);
        verify(writer, only()).store(eq(SEASON_ID), observation.capture());
        assertThat(observation.getValue().items()).containsExactlyInAnyOrder(
                new ObservedItem("TRINKET_1", 270164), new ObservedItem("TRINKET_2", 281215));
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"equipped_items\": null}", "{\"equipped_items\": []}"})
    @ExtendWith(OutputCaptureExtension.class)
    void unavailableEquipmentLogsTheLinkWithoutReplacingTheStoredBuild(String response, CapturedOutput output) {
        expectSummary(MISTWEAVER);
        expectDetails(MISTWEAVER);
        server.expect(requestTo(ROOT + "/equipment" + QUERY))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        service.refreshBuild(SEASON_ID, MISTWEAVER, CANDIDATE);

        verifyNoInteractions(writer);
        assertThat(output.getAll()).contains(ROOT + "/equipment?namespace=profile-eu");
        server.verify();
    }

    @Test
    void failedEquipmentReadPropagatesWithoutReplacingTheStoredBuild() {
        expectSummary(MISTWEAVER);
        expectDetails(MISTWEAVER);
        server.expect(requestTo(ROOT + "/equipment" + QUERY)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThrows(HttpClientErrorException.NotFound.class, () -> service.refreshBuild(SEASON_ID, MISTWEAVER, CANDIDATE));
        verifyNoInteractions(writer);
        server.verify();
    }

    private void expectSummary(Integer spec) {
        server.expect(requestTo(ROOT + QUERY)).andRespond(withSuccess("""
                { "level": 90, "experience": 0, "achievement_points": 15625, "average_item_level": 335,
                  "equipped_item_level": 331, "is_remix": false, "active_spec": %s,
                  "specializations": { "href": "%s/specializations%s" },
                  "equipment": { "href": "%s/equipment?namespace=profile-eu" } }
                """.formatted(specRef(spec), ROOT, QUERY, ROOT), MediaType.APPLICATION_JSON));
    }

    private void expectDetails(Integer spec) {
        server.expect(requestTo(ROOT + "/specializations" + QUERY)).andRespond(withSuccess("""
                { "active_specialization": %s, "specializations": [
                    { "specialization": { "id": 268 }, "loadouts": [{"is_active": true, "talent_loadout_code": "other-spec"}] },
                    { "specialization": { "id": 270 }, "loadouts": [
                        {"is_active": false, "talent_loadout_code": "inactive"},
                        {"is_active": true, "talent_loadout_code": "selected"} ] } ] }
                """.formatted(specRef(spec)), MediaType.APPLICATION_JSON));
    }

    private static String specRef(Integer id) {
        return id == null ? "null" : "{\"id\":" + id + "}";
    }
}
