package com.example.wowflipper.shared.infrastructure;

import com.example.wowflipper.shared.BattleNetGameDataClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BattleNetGameDataClientTests {
    @Test
    void usesForeverNamespaceAndReusesOauthToken() {
        // given
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth.battle.net/token"))
                .andRespond(withSuccess("{\"access_token\":\"token\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/profession/index?namespace=static-forever-eu&locale=en_GB"))
                .andExpect(header("Authorization", "Bearer token"))
                .andRespond(withSuccess("{\"professions\":[{\"id\":164,\"name\":\"Blacksmithing\"}]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/recipe/42?namespace=static-forever-eu&locale=en_GB"))
                .andExpect(header("Authorization", "Bearer token"))
                .andRespond(withSuccess("{\"id\":42}", MediaType.APPLICATION_JSON));
        BattleNetGameDataClient client = new BattleNetGameDataClient(
                builder.build(), "client", "secret", "eu", "forever", "en_GB");

        // when
        Map<String, Object> professions = client.get("profession/index", mapClass());
        Map<String, Object> recipe = client.get("recipe/42", mapClass());

        // then
        assertThat(professions).containsKey("professions");
        assertThat(recipe).containsEntry("id", 42);
        server.verify();
    }

    @Test
    void usesRetailNamespaceWhenConfigured() {
        // given
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth.battle.net/token"))
                .andRespond(withSuccess("{\"access_token\":\"token\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://us.api.blizzard.com/data/wow/item/1?namespace=static-us&locale=en_US"))
                .andRespond(withSuccess("{\"id\":1}", MediaType.APPLICATION_JSON));
        BattleNetGameDataClient client = new BattleNetGameDataClient(
                builder.build(), "client", "secret", "us", "retail", "en_US");

        // when
        Map<String, Object> item = client.get("item/1", mapClass());

        // then
        assertThat(item).containsEntry("id", 1);
        server.verify();
    }

    @Test
    void requiresCredentialsBeforeMakingRequests() {
        // given
        BattleNetGameDataClient client = new BattleNetGameDataClient(
                RestClient.builder().build(), "", "", "eu", "forever", "en_US");

        // when / then
        assertThat(client.isConfigured()).isFalse();
        assertThatThrownBy(() -> client.get("profession/index", mapClass()))
                .isInstanceOf(IllegalStateException.class);
    }

    @SuppressWarnings("unchecked")
    private static <T> Class<T> mapClass() {
        return (Class<T>) Map.class;
    }
}
