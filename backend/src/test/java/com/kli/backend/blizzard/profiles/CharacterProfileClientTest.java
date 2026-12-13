package com.kli.backend.blizzard.profiles;

import com.kli.backend.blizzard.BlizzardApiClient;
import com.kli.backend.blizzard.BlizzardRequestLimiter;
import com.kli.backend.blizzard.enums.Region;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CharacterProfileClientTest {
    @Test
    void fetchesSummaryAndPreservesCharacterLinksSeparatelyFromStaticSpecReference() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var client = new CharacterProfileClient(new BlizzardApiClient(builder.build(), new BlizzardRequestLimiter()));
        String root = "https://eu.api.blizzard.com/profile/wow/character/aggra-portugu%C3%AAs/%C3%A9owyn";
        String spec = "https://eu.api.blizzard.com/data/wow/playable-specialization/270?namespace=static-eu";
        String specProfile = root + "/specializations?namespace=profile-eu";
        String equipment = root + "/equipment?namespace=profile-eu";
        String statistics = root + "/statistics?namespace=profile-eu";
        server.expect(requestTo(root + "?namespace=profile-eu&locale=en_GB"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {
                          "character_class": {"name": "Monk", "id": 10},
                          "active_spec": {"key": {"href": "%s"}, "name": "Mistweaver", "id": 270},
                          "level": 90,
                          "experience": 0,
                          "achievement_points": 15625,
                          "average_item_level": 335,
                          "equipped_item_level": 331,
                          "is_remix": false,
                          "specializations": {"href": "%s"},
                          "equipment": {"href": "%s"},
                          "statistics": {"href": "%s"}
                        }
                        """.formatted(spec, specProfile, equipment, statistics), MediaType.APPLICATION_JSON));

        var summary = client.fetchSummary(Region.EU, "aggra-português", "Éowyn").orElseThrow();

        assertThat(summary.activeSpec().id()).isEqualTo(270);
        assertThat(summary.activeSpec().key().href()).isEqualTo(URI.create(spec));
        assertThat(summary.specializations().href()).isEqualTo(URI.create(specProfile));
        assertThat(summary.equipment().href()).isEqualTo(URI.create(equipment));
        assertThat(summary.statistics().href()).isEqualTo(URI.create(statistics));
        server.verify();
    }

    @ParameterizedTest
    @CsvSource({
            "khadgar, Doflamíngo, khadgar/doflam%C3%ADngo",
            "aggra-português, Doflamíngo, aggra-portugu%C3%AAs/doflam%C3%ADngo",
            "khadgar, Éowyn, khadgar/%C3%A9owyn"
    })
    void fetchesEncodedCharacterProfileAndReadsTopLevelActiveSpec(String realmSlug, String characterName, String expectedAddress) {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var client = new CharacterProfileClient(new BlizzardApiClient(builder.build(), new BlizzardRequestLimiter()));
        server.expect(requestTo("https://eu.api.blizzard.com/profile/wow/character/" + expectedAddress
                        + "/specializations?namespace=profile-eu&locale=en_GB"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {
                          "specializations": [{"specialization": {"id": 103, "name": "Feral"},
                                               "loadouts": [{"is_active": true}]}],
                          "active_specialization": {"id": 104, "name": "Guardian"}
                        }
                        """, MediaType.APPLICATION_JSON));

        var profile = client.fetchSpecializations(Region.EU, realmSlug, characterName);

        assertThat(profile.activeSpecialization().id()).isEqualTo(104);
        server.verify();
    }
}
