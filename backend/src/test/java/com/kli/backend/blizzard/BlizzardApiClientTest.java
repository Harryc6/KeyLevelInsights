package com.kli.backend.blizzard;

import com.kli.backend.blizzard.dto.BlizzardIdRef;
import com.kli.backend.blizzard.leaderboards.dto.LeaderboardDetails;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockMakers;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BlizzardApiClientTest {
    private static final URI SEASON = URI.create("https://eu.api.blizzard.com/data/wow/mythic-keystone/season/8?namespace=dynamic-eu");
    private static final URI TARGET = URI.create(SEASON + "&locale=en_GB");
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final BlizzardRequestLimiter limiter = mock(BlizzardRequestLimiter.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final BlizzardApiClient client = new BlizzardApiClient(builder.build(), limiter);

    @Test
    void retriesTheSameLocalisedGetWithAFreshPermitAfterAnInterruptedBody() {
        expectGet(truncatedBody(new EOFException()));
        expectGet(withSuccess("{\"id\": 8}", MediaType.APPLICATION_JSON));

        assertThat(client.fetchFromBlizzard(SEASON, BlizzardIdRef.class).id()).isEqualTo(8);
        server.verify();
        verify(limiter, times(2)).acquire();
    }

    @Test
    void retriesLeaderboardAfterAnHttp2InternalResetDuringBodyRead() {
        var boardUri = URI.create("https://eu.api.blizzard.com/data/wow/connected-realm/1403/mythic-leaderboard/249/period/1092?namespace=dynamic-eu&locale=en_GB");
        server.expect(requestTo(boardUri)).andExpect(method(HttpMethod.GET))
                .andRespond(truncatedBody(new IOException("closed", new IOException("Received RST_STREAM: Internal error"))));
        server.expect(requestTo(boardUri)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"period":1092,"map_challenge_mode_id":249,"name":"Kings' Rest","leading_groups":[]}
                        """, MediaType.APPLICATION_JSON));

        var board = client.fetchFromBlizzard(boardUri, LeaderboardDetails.class);
        assertThat(board.period()).isEqualTo(1092);
        assertThat(board.dungeonId()).isEqualTo(249);
        server.verify();
        verify(limiter, times(2)).acquire();
    }

    @ParameterizedTest
    @ValueSource(strings = {"closed", "Received RST_STREAM: Cancel"})
    void otherBodyIoFailuresAreNotRetried(String message) {
        var failure = new IOException(message);
        expectGet(truncatedBody(failure));

        var thrown = assertThrows(RestClientException.class, () -> client.fetchFromBlizzard(SEASON, BlizzardIdRef.class));
        assertThat(thrown).hasRootCause(failure);
        server.verify();
        verify(limiter).acquire();
    }

    @Test
    void threeTruncatedBodiesReportTheRequestedUriAndLastFailure() {
        var last = new EOFException("third read");
        expectGet(truncatedBody(new EOFException()));
        expectGet(truncatedBody(new EOFException()));
        expectGet(truncatedBody(last));

        var thrown = assertThrows(RestClientException.class, () -> client.fetchFromBlizzard(SEASON, BlizzardIdRef.class));
        assertThat(thrown.getMessage()).contains("3 attempts", TARGET.toString());
        assertThat(thrown).hasCauseInstanceOf(RestClientException.class).hasRootCause(last);
        server.verify();
        verify(limiter, times(3)).acquire();
    }

    @ParameterizedTest
    @EnumSource(value = HttpStatus.class, names = {"INTERNAL_SERVER_ERROR", "BAD_GATEWAY", "SERVICE_UNAVAILABLE", "GATEWAY_TIMEOUT"})
    void retriesTransientStatusThenReturnsTheSuccessfulResponse(HttpStatus status) {
        expectGet(withStatus(status));
        expectGet(withSuccess("{\"id\": 8}", MediaType.APPLICATION_JSON));

        assertThat(client.fetchFromBlizzard(SEASON, BlizzardIdRef.class).id()).isEqualTo(8);
        server.verify();
        verify(limiter, times(2)).acquire();
    }

    @Test
    void threeDownstreamErrorsReportTheUriStatusAndFinalProviderResponse() {
        expectGet(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        expectGet(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        expectGet(withStatus(HttpStatus.INTERNAL_SERVER_ERROR).body("Downstream Error"));

        var thrown = assertThrows(RestClientException.class, () -> client.fetchFromBlizzard(SEASON, BlizzardIdRef.class));
        assertThat(thrown.getMessage()).contains("3 attempts", "HTTP 500", TARGET.toString());
        assertThat(thrown.getCause()).isInstanceOfSatisfying(RestClientResponseException.class, cause -> {
            assertThat(cause.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(cause.getResponseBodyAsString()).isEqualTo("Downstream Error");
        });
        server.verify();
        verify(limiter, times(3)).acquire();
    }

    @Test
    void httpAndBodyReadFailuresShareTheSameAttemptBudget() {
        expectGet(withStatus(HttpStatus.BAD_GATEWAY));
        expectGet(truncatedBody(new EOFException()));
        expectGet(withStatus(HttpStatus.GATEWAY_TIMEOUT));

        var thrown = assertThrows(RestClientException.class, () -> client.fetchFromBlizzard(SEASON, BlizzardIdRef.class));
        assertThat(thrown.getMessage()).contains("3 attempts", "HTTP 504", TARGET.toString());
        server.verify();
        verify(limiter, times(3)).acquire();
    }

    @Test
    void interruptionStopsBackoffWithoutTakingAnotherPermit() {
        expectGet(request -> {
            Thread.currentThread().interrupt();
            return truncatedBody(new EOFException()).createResponse(request);
        });
        try {
            var thrown = assertThrows(IllegalStateException.class, () -> client.fetchFromBlizzard(SEASON, BlizzardIdRef.class));
            assertThat(thrown).hasCauseInstanceOf(InterruptedException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
        server.verify();
        verify(limiter).acquire();
    }

    @ParameterizedTest
    @EnumSource(value = HttpStatus.class, names = {"NOT_FOUND", "UNAUTHORIZED", "FORBIDDEN", "TOO_MANY_REQUESTS", "NOT_IMPLEMENTED"})
    void otherHttpFailuresAreNotRetried(HttpStatus status) {
        expectGet(withStatus(status));
        var thrown = assertThrows(RestClientResponseException.class, () -> client.fetchFromBlizzard(SEASON, BlizzardIdRef.class));
        assertThat(thrown.getStatusCode()).isEqualTo(status);
        server.verify();
        verify(limiter).acquire();
    }

    @Test
    void malformedJsonWithoutTransportEofIsNotRetried() {
        expectGet(withSuccess("{\"id\":!}", MediaType.APPLICATION_JSON));
        assertThrows(RestClientException.class, () -> client.fetchFromBlizzard(SEASON, BlizzardIdRef.class));
        server.verify();
        verify(limiter).acquire();
    }

    private void expectGet(ResponseCreator response) {
        server.expect(requestTo(TARGET)).andExpect(method(HttpMethod.GET)).andRespond(response);
    }

    private static ResponseCreator truncatedBody(IOException failure) {
        return request -> {
            var body = new SequenceInputStream(new ByteArrayInputStream("{\"id\":".getBytes(StandardCharsets.UTF_8)),
                    new InputStream() {
                        @Override public int read() throws IOException { throw failure; }
                    });
            var response = new MockClientHttpResponse(body, HttpStatus.OK);
            response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            return response;
        };
    }
}
