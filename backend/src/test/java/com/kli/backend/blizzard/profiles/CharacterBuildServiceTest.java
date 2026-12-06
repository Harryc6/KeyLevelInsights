package com.kli.backend.blizzard.profiles;

import com.kli.backend.blizzard.BlizzardApiClient;
import com.kli.backend.blizzard.BlizzardRequestLimiter;
import com.kli.backend.characters.RankedSpecEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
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
    void matchingReadsReturnTheSelectedLoadoutForTheCandidate() {
        expectSummary(MISTWEAVER);
        expectDetails(MISTWEAVER);
        var observation = service.observeBuild(MISTWEAVER, CANDIDATE).orElseThrow();
        assertThat(observation.characterId()).isEqualTo(CANDIDATE.characterId());
        assertThat(observation.specId()).isEqualTo(MISTWEAVER);
        assertThat(observation.loadoutCode()).isEqualTo("selected");
        server.verify();
    }

    private void expectSummary(Integer spec) {
        server.expect(requestTo(ROOT + QUERY)).andRespond(withSuccess("""
                { "level": 90, "experience": 0, "achievement_points": 15625, "average_item_level": 335,
                  "equipped_item_level": 331, "is_remix": false, "active_spec": %s,
                  "specializations": { "href": "%s/specializations%s" } }
                """.formatted(specRef(spec), ROOT, QUERY), MediaType.APPLICATION_JSON));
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
