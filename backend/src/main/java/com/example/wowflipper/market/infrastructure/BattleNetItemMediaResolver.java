package com.example.wowflipper.market.infrastructure;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
public class BattleNetItemMediaResolver {
    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;
    private final String region;
    private final String locale;
    private final Cache<Integer, Optional<URI>> iconCache = Caffeine.newBuilder()
            .maximumSize(20_000)
            .expireAfterWrite(Duration.ofDays(30))
            .build();
    private final Cache<Integer, Optional<ItemMetadata>> itemMetadataCache = Caffeine.newBuilder()
            .maximumSize(20_000)
            .expireAfterWrite(Duration.ofDays(30))
            .build();
    private final Cache<Integer, Optional<ItemClass>> itemClassCache = Caffeine.newBuilder()
            .maximumSize(100)
            .expireAfterWrite(Duration.ofDays(30))
            .build();
    private volatile CachedToken cachedToken;

    @Autowired
    public BattleNetItemMediaResolver(
            RestClient.Builder restClientBuilder,
            @Value("${wowflipper.blizzard.client-id:}") String clientId,
            @Value("${wowflipper.blizzard.client-secret:}") String clientSecret,
            @Value("${wowflipper.blizzard.region:us}") String region,
            @Value("${wowflipper.blizzard.locale:en_US}") String locale
    ) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = restClientBuilder.requestFactory(requestFactory).build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.region = validRegion(region);
        this.locale = locale;
    }

    BattleNetItemMediaResolver(RestClient restClient, String clientId, String clientSecret, String region) {
        this.restClient = restClient;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.region = validRegion(region);
        this.locale = "en_US";
    }

    public Optional<ItemMetadata> resolveItemMetadata(int itemId) {
        if (itemId <= 0 || clientId.isBlank() || clientSecret.isBlank()) return Optional.empty();
        Optional<ItemMetadata> cached = itemMetadataCache.getIfPresent(itemId);
        if (cached != null) return cached;
        try {
            Item item = restClient.get()
                    .uri(itemUri(itemId))
                    .headers(headers -> headers.setBearerAuth(accessToken()))
                    .retrieve()
                    .body(Item.class);
            Optional<ItemMetadata> metadata = Optional.ofNullable(item)
                    .map(value -> new ItemMetadata(value.name(), value.itemClass(), value.itemSubclass()));
            itemMetadataCache.put(itemId, metadata);
            return metadata;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) itemMetadataCache.put(itemId, Optional.empty());
            else log.warn("Battle.net item lookup failed: itemId={} status={}", itemId, exception.getStatusCode().value());
        } catch (RestClientException | IllegalStateException exception) {
            log.warn("Battle.net item lookup failed: itemId={} message={}", itemId, exception.getMessage());
        }
        return Optional.empty();
    }

    public Optional<ItemCategoryMetadata> resolveCategoryMetadata(int classId, int subclassId) {
        if (classId < 0 || subclassId < 0 || clientId.isBlank() || clientSecret.isBlank()) return Optional.empty();
        Optional<ItemClass> cached = itemClassCache.getIfPresent(classId);
        if (cached == null) {
            try {
                ItemClass itemClass = restClient.get()
                        .uri(itemClassUri(classId))
                        .headers(headers -> headers.setBearerAuth(accessToken()))
                        .retrieve()
                        .body(ItemClass.class);
                cached = Optional.ofNullable(itemClass);
                itemClassCache.put(classId, cached);
            } catch (RestClientResponseException exception) {
                if (exception.getStatusCode().value() == 404) itemClassCache.put(classId, Optional.empty());
                else log.warn("Battle.net item-class lookup failed: classId={} status={}", classId, exception.getStatusCode().value());
                return Optional.empty();
            } catch (RestClientException | IllegalStateException exception) {
                log.warn("Battle.net item-class lookup failed: classId={} message={}", classId, exception.getMessage());
                return Optional.empty();
            }
        }
        return cached.flatMap(itemClass -> itemClass.subclasses() == null ? Optional.empty()
                : itemClass.subclasses().stream()
                .filter(subclass -> subclass.id() == subclassId)
                .findFirst()
                .map(subclass -> new ItemCategoryMetadata(itemClass.id(), itemClass.name(), subclass.id(), subclass.name())));
    }

    public Optional<URI> resolveIconUrl(int itemId) {
        if (itemId <= 0 || clientId.isBlank() || clientSecret.isBlank()) {
            return Optional.empty();
        }

        Optional<URI> cached = iconCache.getIfPresent(itemId);
        if (cached != null) return cached;

        try {
            Optional<URI> iconUrl = fetchIconUrl(itemId);
            iconCache.put(itemId, iconUrl);
            return iconUrl;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                iconCache.put(itemId, Optional.empty());
            } else {
                log.warn("Battle.net item media lookup failed: itemId={} status={}",
                        itemId, exception.getStatusCode().value());
            }
        } catch (RestClientException | IllegalStateException exception) {
            log.warn("Battle.net item media lookup failed: itemId={} message={}", itemId, exception.getMessage());
        }
        return Optional.empty();
    }

    private Optional<URI> fetchIconUrl(int itemId) {
        ItemMedia media = restClient.get()
                .uri(itemMediaUri(itemId))
                .headers(headers -> headers.setBearerAuth(accessToken()))
                .retrieve()
                .body(ItemMedia.class);

        if (media == null || media.assets() == null) return Optional.empty();
        return media.assets().stream()
                .filter(asset -> "icon".equals(asset.key()))
                .map(MediaAsset::value)
                .filter(this::isTrustedImageUrl)
                .map(URI::create)
                .findFirst();
    }

    private URI itemMediaUri(int itemId) {
        return UriComponentsBuilder.newInstance()
                .scheme("https")
                .host(region + ".api.blizzard.com")
                .pathSegment("data", "wow", "media", "item", Integer.toString(itemId))
                .queryParam("namespace", "static-" + region)
                .queryParam("locale", locale)
                .build()
                .toUri();
    }

    private URI itemUri(int itemId) {
        return apiUri("item", itemId);
    }

    private URI itemClassUri(int classId) {
        return apiUri("item-class", classId);
    }

    private URI apiUri(String resource, int id) {
        return UriComponentsBuilder.newInstance()
                .scheme("https")
                .host(region + ".api.blizzard.com")
                .pathSegment("data", "wow", resource, Integer.toString(id))
                .queryParam("namespace", "static-" + region)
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

    private boolean isTrustedImageUrl(String value) {
        if (value == null || value.isBlank()) return false;
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme())
                    && host != null
                    && host.startsWith("render")
                    && host.endsWith(".worldofwarcraft.com");
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private String validRegion(String value) {
        return List.of("us", "eu", "kr", "tw").contains(value.toLowerCase()) ? value.toLowerCase() : "us";
    }

    private record CachedToken(String value, Instant expiresAt) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OAuthToken(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("expires_in") long expiresIn
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ItemMedia(List<MediaAsset> assets) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MediaAsset(String key, String value) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(String name, @JsonProperty("item_class") ItemCategory itemClass,
                       @JsonProperty("item_subclass") ItemCategory itemSubclass) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ItemCategory(int id, String name) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ItemClass(int id, String name, @JsonProperty("item_subclasses") List<ItemCategory> subclasses) {
    }

    public record ItemMetadata(String name, ItemCategory itemClass, ItemCategory itemSubclass) {
    }

    public record ItemCategoryMetadata(int classId, String className, int subclassId, String subclassName) {
    }
}
