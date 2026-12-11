package com.example.wowflipper.market.infrastructure;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.example.wowflipper.shared.BattleNetGameDataClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class BattleNetItemMediaResolver {
    private final BattleNetGameDataClient gameData;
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

    public Optional<ItemMetadata> resolveItemMetadata(int itemId) {
        if (itemId <= 0 || !gameData.isConfigured()) return Optional.empty();
        Optional<ItemMetadata> cached = itemMetadataCache.getIfPresent(itemId);
        if (cached != null) return cached;
        try {
            Item item = gameData.get("item/" + itemId, Item.class);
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
        if (classId < 0 || subclassId < 0 || !gameData.isConfigured()) return Optional.empty();
        Optional<ItemClass> cached = itemClassCache.getIfPresent(classId);
        if (cached == null) {
            try {
                cached = Optional.ofNullable(gameData.get("item-class/" + classId, ItemClass.class));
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
        if (itemId <= 0 || !gameData.isConfigured()) return Optional.empty();
        Optional<URI> cached = iconCache.getIfPresent(itemId);
        if (cached != null) return cached;
        try {
            ItemMedia media = gameData.get("media/item/" + itemId, ItemMedia.class);
            Optional<URI> iconUrl = media == null || media.assets() == null ? Optional.empty()
                    : media.assets().stream()
                    .filter(asset -> "icon".equals(asset.key()))
                    .map(MediaAsset::value)
                    .filter(BattleNetItemMediaResolver::isTrustedImageUrl)
                    .map(URI::create)
                    .findFirst();
            iconCache.put(itemId, iconUrl);
            return iconUrl;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) iconCache.put(itemId, Optional.empty());
            else log.warn("Battle.net item media lookup failed: itemId={} status={}", itemId, exception.getStatusCode().value());
        } catch (RestClientException | IllegalStateException exception) {
            log.warn("Battle.net item media lookup failed: itemId={} message={}", itemId, exception.getMessage());
        }
        return Optional.empty();
    }

    private static boolean isTrustedImageUrl(String value) {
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

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ItemMedia(List<MediaAsset> assets) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MediaAsset(String key, String value) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(String name, @JsonProperty("item_class") ItemCategory itemClass,
                       @JsonProperty("item_subclass") ItemCategory itemSubclass) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ItemCategory(int id, String name) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ItemClass(int id, String name, @JsonProperty("item_subclasses") List<ItemCategory> subclasses) { }

    public record ItemMetadata(String name, ItemCategory itemClass, ItemCategory itemSubclass) { }

    public record ItemCategoryMetadata(int classId, String className, int subclassId, String subclassName) { }
}
