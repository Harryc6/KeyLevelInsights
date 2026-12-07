package com.kli.backend.blizzard.profiles;

import com.kli.backend.blizzard.BlizzardApiClient;
import com.kli.backend.blizzard.BlizzardRequestLimiter;
import com.kli.backend.characters.RankedSpecEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CharacterBuildServiceTest {
    private static final int MISTWEAVER = 270;
    private static final String ROOT = "https://eu.api.blizzard.com/profile/wow/character/emerald-dream/ekirn";
    private static final String QUERY = "?namespace=profile-eu&locale=en_GB";
    private static final RankedSpecEntry CANDIDATE = new RankedSpecEntry(42, "Ekirn", "emerald-dream", "eu", BigDecimal.TEN, 1, 100);

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final CharacterBuildService service = new CharacterBuildService(
            new CharacterProfileClient(new BlizzardApiClient(builder.build(), new BlizzardRequestLimiter())));

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = 268)
    void unknownOrOffSpecSummaryDoesNotFetchLoadouts(Integer summarySpec) {
        expectSummary(summarySpec);
        assertThat(service.observeBuild(MISTWEAVER, CANDIDATE)).isEmpty();
        server.verify();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = 268)
    void unknownOrChangedDetailSpecRejectsEvenAnActiveSavedMistweaverLoadout(Integer detailSpec) {
        expectSummary(MISTWEAVER);
        expectDetails(detailSpec);
        assertThat(service.observeBuild(MISTWEAVER, CANDIDATE)).isEmpty();
        server.verify();
    }

    @Test
    void matchingReadsReturnTheSelectedLoadoutAndBothEquippedTrinkets() {
        expectSummary(MISTWEAVER);
        expectDetails(MISTWEAVER);
        server.expect(requestTo(ROOT + "/equipment" + QUERY)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(new ClassPathResource("blizzard/character-equipment.json"), MediaType.APPLICATION_JSON));
        var observation = service.observeBuild(MISTWEAVER, CANDIDATE).orElseThrow();
        assertThat(observation.characterId()).isEqualTo(CANDIDATE.characterId());
        assertThat(observation.specId()).isEqualTo(MISTWEAVER);
        assertThat(observation.loadoutCode()).isEqualTo("selected");
        assertThat(observation.items()).contains(new ObservedItem("TRINKET_1", 270164), new ObservedItem("TRINKET_2", 281215));
        server.verify();
    }

    @Test
    void failedEquipmentReadIsNotAnObservationWithNoItems() {
        expectSummary(MISTWEAVER);
        expectDetails(MISTWEAVER);
        server.expect(requestTo(ROOT + "/equipment" + QUERY)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThrows(HttpClientErrorException.NotFound.class, () -> service.observeBuild(MISTWEAVER, CANDIDATE));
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
