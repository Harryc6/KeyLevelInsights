package com.kli.backend.blizzard.leaderboards;

import com.kli.backend.blizzard.BlizzardApiClient;
import com.kli.backend.blizzard.enums.Region;
import com.kli.backend.blizzard.leaderboards.dto.LeaderboardDetails;
import com.kli.backend.blizzard.leaderboards.dto.LeaderboardIndex;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockMakers;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class LeaderboardClientTest {
    private static final URI URI_7130 = URI.create("https://tw.api.blizzard.com/data/wow/connected-realm/7130/mythic-leaderboard/166/period/866?namespace=dynamic-tw&locale=en_GB");
    private final BlizzardApiClient api = mock(BlizzardApiClient.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final LeaderboardClient client = new LeaderboardClient(api);

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void currentAndHistoricalDetail404sAreReportedAsUnavailable(CapturedOutput output) {
        when(api.buildUrl(anyString(), any(), any(), any())).thenCallRealMethod();
        var notFound = HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Not Found", HttpHeaders.EMPTY, null, null);
        when(api.fetchFromBlizzard(URI_7130, LeaderboardDetails.class)).thenThrow(notFound);

        assertThat(client.fetchHistoricalLeaderboard(7130, 166, 866, Region.TW)).isEmpty();
        assertThat(client.fetchLeaderboard(URI_7130)).isEmpty();
        assertThat(output.getAll().lines())
                .noneMatch(line -> line.contains("WARN") && line.contains(URI_7130.toString()));

        verify(api, times(2)).fetchFromBlizzard(URI_7130, LeaderboardDetails.class);
    }

    @Test
    void missingIndexPropagatesRatherThanIndicatingNoBoards() {
        var index = URI.create("https://tw.api.blizzard.com/data/wow/connected-realm/7130/mythic-leaderboard/index?namespace=dynamic-tw");
        var notFound = HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Not Found", HttpHeaders.EMPTY, null, null);
        when(api.fetchFromBlizzard(index, LeaderboardIndex.class)).thenThrow(notFound);

        assertSame(notFound, assertThrows(HttpClientErrorException.NotFound.class, () -> client.fetchLeaderboardIndex(index)));
    }

    @ParameterizedTest
    @EnumSource(value = HttpStatus.class, names = {"UNAUTHORIZED", "FORBIDDEN"})
    void historicalAuthFailuresPropagate(HttpStatus status) {
        when(api.buildUrl(anyString(), any(), any(), any())).thenCallRealMethod();
        var failure = HttpClientErrorException.create(status, status.getReasonPhrase(), HttpHeaders.EMPTY, null, null);
        when(api.fetchFromBlizzard(URI_7130, LeaderboardDetails.class)).thenThrow(failure);
        assertSame(failure, assertThrows(failure.getClass(), () -> client.fetchHistoricalLeaderboard(7130, 166, 866, Region.TW)));
        verify(api).fetchFromBlizzard(URI_7130, LeaderboardDetails.class);
    }
}
