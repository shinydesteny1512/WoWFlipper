package com.example.wowflipper.market.infrastructure;

import com.example.wowflipper.shared.BattleNetGameDataClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import org.springframework.http.HttpStatus;

class BattleNetItemMediaResolverTests {
    @Test
    void resolvesAndCachesItemAndCategoryMetadata() {
        // given
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth.battle.net/token"))
                .andRespond(withSuccess("{\"access_token\":\"token\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/item/19019?namespace=static-forever-eu&locale=en_US"))
                .andRespond(withSuccess("{\"name\":\"Thunderfury\",\"item_class\":{\"id\":2,\"name\":\"Weapon\"},\"item_subclass\":{\"id\":7,\"name\":\"One-Handed Swords\"}}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/item-class/2?namespace=static-forever-eu&locale=en_US"))
                .andRespond(withSuccess("{\"id\":2,\"name\":\"Weapon\",\"item_subclasses\":[{\"id\":7,\"name\":\"One-Handed Swords\"}]}", MediaType.APPLICATION_JSON));
        BattleNetItemMediaResolver resolver = resolver(builder, "client", "secret");

        // when
        var item = resolver.resolveItemMetadata(19019);
        var cachedItem = resolver.resolveItemMetadata(19019);
        var category = resolver.resolveCategoryMetadata(2, 7);

        // then
        assertThat(item).contains(new BattleNetItemMediaResolver.ItemMetadata("Thunderfury",
                new BattleNetItemMediaResolver.ItemCategory(2, "Weapon"),
                new BattleNetItemMediaResolver.ItemCategory(7, "One-Handed Swords")));
        assertThat(cachedItem).isEqualTo(item);
        assertThat(category).contains(new BattleNetItemMediaResolver.ItemCategoryMetadata(
                2, "Weapon", 7, "One-Handed Swords"));
        server.verify();
    }

    @Test
    void resolvesAndCachesTrustedIconUrl() {
        // given
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth.battle.net/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\":\"token\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/media/item/19019?namespace=static-forever-eu&locale=en_US"))
                .andExpect(header("Authorization", "Bearer token"))
                .andRespond(withSuccess("{\"assets\":[{\"key\":\"icon\",\"value\":\"https://render-eu.worldofwarcraft.com/icons/56/icon.jpg\"}]}", MediaType.APPLICATION_JSON));
        BattleNetItemMediaResolver resolver = resolver(builder, "client", "secret");

        // when
        Optional<URI> first = resolver.resolveIconUrl(19019);
        Optional<URI> second = resolver.resolveIconUrl(19019);

        // then
        assertThat(first).contains(URI.create("https://render-eu.worldofwarcraft.com/icons/56/icon.jpg"));
        assertThat(second).isEqualTo(first);
        server.verify();
    }

    @Test
    void skipsLookupWhenCredentialsAreMissing() {
        // given
        BattleNetItemMediaResolver resolver = resolver(RestClient.builder(), "", "");

        // when
        Optional<URI> result = resolver.resolveIconUrl(19019);

        // then
        assertThat(result).isEmpty();
    }

    @Test
    void rejectsUntrustedImageHost() {
        // given
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth.battle.net/token"))
                .andRespond(withSuccess("{\"access_token\":\"token\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/media/item/19019?namespace=static-forever-eu&locale=en_US"))
                .andRespond(withSuccess("{\"assets\":[{\"key\":\"icon\",\"value\":\"https://example.com/icon.jpg\"}]}", MediaType.APPLICATION_JSON));
        BattleNetItemMediaResolver resolver = resolver(builder, "client", "secret");

        // when
        Optional<URI> result = resolver.resolveIconUrl(19019);

        // then
        assertThat(result).isEmpty();
        server.verify();
    }

    @Test
    void cachesNotFoundItems() {
        // given
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth.battle.net/token"))
                .andRespond(withSuccess("{\"access_token\":\"token\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/media/item/19019?namespace=static-forever-eu&locale=en_US"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        BattleNetItemMediaResolver resolver = resolver(builder, "client", "secret");

        // when
        Optional<URI> first = resolver.resolveIconUrl(19019);
        Optional<URI> second = resolver.resolveIconUrl(19019);

        // then
        assertThat(first).isEmpty();
        assertThat(second).isEmpty();
        server.verify();
    }

    private BattleNetItemMediaResolver resolver(RestClient.Builder builder, String clientId, String clientSecret) {
        BattleNetGameDataClient client = new BattleNetGameDataClient(
                builder.build(), clientId, clientSecret, "eu", "forever", "en_US");
        return new BattleNetItemMediaResolver(client);
    }
}
