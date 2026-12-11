package com.example.wowflipper.crafting.infrastructure;

import com.example.wowflipper.shared.BattleNetGameDataClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BlizzardProfessionCatalogClientTests {
    @Test
    void readsProfessionRecipeDetailsAndMarksMissingReagentsForAddonFallback() {
        // given
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
        server.expect(requestTo("https://oauth.battle.net/token"))
                .andRespond(withSuccess("{\"access_token\":\"token\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/profession/index?namespace=static-forever-eu&locale=en_US"))
                .andRespond(withSuccess("{\"professions\":[{\"id\":164,\"name\":\"Blacksmithing\"}]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/profession/164?namespace=static-forever-eu&locale=en_US"))
                .andRespond(withSuccess("{\"id\":164,\"name\":\"Blacksmithing\",\"skill_tiers\":[{\"id\":171,\"name\":\"Classic\"}]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/profession/164/skill-tier/171?namespace=static-forever-eu&locale=en_US"))
                .andRespond(withSuccess("{\"id\":171,\"categories\":[{\"name\":\"Weapons\",\"recipes\":[{\"id\":42,\"name\":\"Steel Sword\"},{\"id\":43,\"name\":\"Missing Data Recipe\"}]}]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/recipe/42?namespace=static-forever-eu&locale=en_US"))
                .andRespond(withSuccess("{\"id\":42,\"name\":\"Steel Sword\",\"crafted_item\":{\"id\":123},\"crafted_quantity\":{\"value\":2},\"reagents\":[{\"reagent\":{\"id\":456},\"quantity\":5}]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://eu.api.blizzard.com/data/wow/recipe/43?namespace=static-forever-eu&locale=en_US"))
                .andRespond(withSuccess("{\"id\":43,\"name\":\"Missing Data Recipe\",\"crafted_item\":{\"id\":124},\"crafted_quantity\":{\"value\":1}}", MediaType.APPLICATION_JSON));
        var client = new BlizzardProfessionCatalogClient(new BattleNetGameDataClient(
                builder.build(), "client", "secret", "eu", "forever", "en_US"));
        List<String> progress = new ArrayList<>();

        // when
        var catalog = client.fetchRecipes(List.of(164), (processed, total) -> progress.add(processed + "/" + total));

        // then
        assertThat(catalog.discoveredRecipes()).isEqualTo(2);
        assertThat(catalog.loadedRecipes()).isEqualTo(2);
        assertThat(catalog.recipes()).filteredOn(BlizzardProfessionCatalogClient.ApiRecipe::supported)
                .singleElement().satisfies(recipe -> {
                    assertThat(recipe.professionId()).isEqualTo(164);
                    assertThat(recipe.outputItemId()).isEqualTo(123);
                    assertThat(recipe.outputQuantity()).isEqualTo(2);
                    assertThat(recipe.reagents()).hasSize(1);
                });
        assertThat(catalog.recipes()).filteredOn(recipe -> !recipe.supported())
                .singleElement().satisfies(recipe -> assertThat(recipe.reagents()).isEmpty());
        assertThat(progress).contains("0/2", "2/2");
        server.verify();
    }
}
