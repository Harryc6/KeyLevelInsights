package com.kli.backend.blizzard;

import com.kli.backend.blizzard.enums.Locale;
import com.kli.backend.blizzard.enums.Namespace;
import com.kli.backend.blizzard.enums.Region;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.EOFException;
import java.io.IOException;
import java.net.URI;

import static org.springframework.security.oauth2.client.web.client.RequestAttributeClientRegistrationIdResolver.clientRegistrationId;
import static org.springframework.security.oauth2.client.web.client.RequestAttributePrincipalResolver.principal;


@Component
public class BlizzardApiClient {

    private static final Logger log = LoggerFactory.getLogger(BlizzardApiClient.class);
    private static final int MAX_FETCH_ATTEMPTS = 3;

    private final RestClient restClient;

    private final BlizzardRequestLimiter limiter;

    public BlizzardApiClient(RestClient restClient, BlizzardRequestLimiter limiter) {
        this.restClient = restClient;
        this.limiter = limiter;
    }

    public <T> T fetchFromBlizzard(URI uri, Class<T> responseType) {
        validateBlizzardURI(uri);
        URI localisedUri = getLocalisedUri(uri);
        log.debug("Fetching {} from Blizzard at {}", responseType.getSimpleName(), localisedUri);

        for (int attempt = 1; ; attempt++) {
            try {
                return fetchOnce(localisedUri, responseType);
            } catch (RestClientException failure) {
                String reason = retryReasonOrThrow(failure);
                if (attempt == MAX_FETCH_ATTEMPTS) {
                    throw new RestClientException("Blizzard GET failed after %d attempts (%s): %s"
                            .formatted(attempt, reason, localisedUri), failure);
                }

                long delayMs = 250L * attempt;
                log.warn("Retrying Blizzard GET: uri={} reason={} attempt={}/{} retryInMs={}",
                        localisedUri, reason, attempt, MAX_FETCH_ATTEMPTS, delayMs);
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted retrying Blizzard GET: " + localisedUri, interrupted);
                }
            }
        }
    }

    private static String retryReasonOrThrow(RestClientException failure) {
        if (failure instanceof RestClientResponseException response) {
            int status = response.getStatusCode().value();
            return switch (status) {
                case 500, 502, 503, 504 -> "HTTP " + status;
                default -> throw failure;
            };
        }
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof EOFException) return "truncated response";
            // The JDK HTTP/2 client exposes this reset code as an IOException message.
            if (cause instanceof IOException && "Received RST_STREAM: Internal error".equals(cause.getMessage())) {
                return "HTTP/2 stream reset (internal error)";
            }
        }
        throw failure;
    }

    private <T> T fetchOnce(URI uri, Class<T> responseType) {
        limiter.acquire();
        T response = restClient.get()
                .uri(uri)
                .attributes(clientRegistrationId("blizzard"))
                .attributes(principal("kli-collector"))
                .retrieve()
                .body(responseType);

        if (response == null) throw new IllegalStateException("Blizzard returned no response body for " + uri);
        log.debug("Fetched {} from Blizzard at {}", responseType.getSimpleName(), uri);
        return response;
    }

    private static URI getLocalisedUri(URI uri) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUri(uri);
        if (builder.build(true).getQueryParams().containsKey("locale")) return uri;
        return builder
                .queryParam("locale", Locale.EN_GB)
                .build(true)
                .toUri();
    }

    private static void validateBlizzardURI(URI uri) {
        String host = uri.getHost();
        boolean allowedScheme = uri.getScheme().equalsIgnoreCase("https");
        boolean allowedHost = host != null && (host.endsWith(".api.blizzard.com") || "gateway.battlenet.com.cn".equalsIgnoreCase(host));
        boolean allowedPath = uri.getPath().startsWith("/data/wow/") || uri.getPath().startsWith("/profile/wow/character/");
        if (!allowedScheme) throw new IllegalArgumentException("Unexpected Blizzard API URI: " + uri);
        if (!allowedHost) throw new IllegalArgumentException("Unexpected Blizzard API URI: " + uri);
        if (!allowedPath) throw new IllegalArgumentException("Unexpected Blizzard API URI: " + uri);
    }

    public URI buildUrl(String path, Region region, Namespace namespace, Locale locale) {
        String host = region + ".api.blizzard.com";
        if (region.equals(Region.CN)) host = "gateway.battlenet.com.cn";
        return UriComponentsBuilder.newInstance()
                .scheme("https")
                .host(host)
                .path(path)
                .queryParam("namespace", namespace.forRegion(region))
                .queryParam("locale", locale)
                .build(true)
                .toUri();
    }
}
