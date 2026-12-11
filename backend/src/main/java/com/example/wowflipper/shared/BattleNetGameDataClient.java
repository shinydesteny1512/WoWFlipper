package com.example.wowflipper.shared;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;

@Component
@Slf4j
public class BattleNetGameDataClient {
    private static final Set<String> REGIONS = Set.of("us", "eu", "kr", "tw");

    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;
    private final String region;
    private final String product;
    private final String locale;
    private volatile CachedToken cachedToken;

    @Autowired
    public BattleNetGameDataClient(
            RestClient.Builder restClientBuilder,
            @Value("${wowflipper.blizzard.client-id:}") String clientId,
            @Value("${wowflipper.blizzard.client-secret:}") String clientSecret,
            @Value("${wowflipper.blizzard.region:eu}") String region,
            @Value("${wowflipper.blizzard.product:forever}") String product,
            @Value("${wowflipper.blizzard.locale:en_US}") String locale
    ) {
        this(createRestClient(restClientBuilder), clientId, clientSecret, region, product, locale);
    }

    public BattleNetGameDataClient(RestClient restClient, String clientId, String clientSecret,
                                   String region, String product, String locale) {
        this.restClient = restClient;
        this.clientId = clientId == null ? "" : clientId;
        this.clientSecret = clientSecret == null ? "" : clientSecret;
        this.region = validRegion(region);
        this.product = validProduct(product);
        this.locale = locale == null || locale.isBlank() ? "en_US" : locale;
    }

    private static RestClient createRestClient(RestClient.Builder restClientBuilder) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        return restClientBuilder.requestFactory(requestFactory).build();
    }

    public <T> T get(String resourcePath, Class<T> responseType) {
        if (!isConfigured()) {
            throw new IllegalStateException("Battle.net API credentials are not configured");
        }
        return restClient.get()
                .uri(apiUri(resourcePath))
                .headers(headers -> headers.setBearerAuth(accessToken()))
                .retrieve()
                .body(responseType);
    }

    public boolean isConfigured() {
        return !clientId.isBlank() && !clientSecret.isBlank();
    }

    private URI apiUri(String resourcePath) {
        String namespace = product.equals("retail")
                ? "static-" + region
                : "static-" + product + "-" + region;
        return UriComponentsBuilder.newInstance()
                .scheme("https")
                .host(region + ".api.blizzard.com")
                .path("/data/wow/")
                .path(resourcePath)
                .queryParam("namespace", namespace)
                .queryParam("locale", locale)
                .build()
                .toUri();
    }

    private String accessToken() {
        CachedToken current = cachedToken;
        if (current != null && current.expiresAt().isAfter(Instant.now().plusSeconds(30))) {
            return current.value();
        }

        synchronized (this) {
            current = cachedToken;
            if (current != null && current.expiresAt().isAfter(Instant.now().plusSeconds(30))) {
                return current.value();
            }
            OAuthToken response = restClient.post()
                    .uri("https://oauth.battle.net/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .headers(headers -> headers.setBasicAuth(clientId, clientSecret))
                    .body("grant_type=client_credentials")
                    .retrieve()
                    .body(OAuthToken.class);
            if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
                throw new IllegalStateException("Battle.net OAuth returned no access token");
            }
            long validSeconds = Math.max(response.expiresIn() - 60, 60);
            cachedToken = new CachedToken(response.accessToken(), Instant.now().plusSeconds(validSeconds));
            return cachedToken.value();
        }
    }

    private String validRegion(String value) {
        String normalized = value == null ? "" : value.toLowerCase(Locale.ROOT);
        return REGIONS.contains(normalized) ? normalized : "eu";
    }

    private String validProduct(String value) {
        String normalized = value == null ? "" : value.toLowerCase(Locale.ROOT);
        if (normalized.isBlank()) return "forever";
        if (!normalized.matches("[a-z0-9-]{1,32}")) {
            log.warn("Invalid Battle.net product namespace; using Forever namespace");
            return "forever";
        }
        return normalized;
    }

    private record CachedToken(String value, Instant expiresAt) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OAuthToken(@JsonProperty("access_token") String accessToken,
                             @JsonProperty("expires_in") long expiresIn) { }
}
