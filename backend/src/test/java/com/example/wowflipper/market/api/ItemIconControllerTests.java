package com.example.wowflipper.market.api;

import com.example.wowflipper.market.infrastructure.BattleNetItemMediaResolver;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.net.URI;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ItemIconControllerTests {
    @Test
    void redirectsToResolvedIconAndCachesResponse() {
        // given
        BattleNetItemMediaResolver resolver = mock(BattleNetItemMediaResolver.class);
        when(resolver.resolveIconUrl(19019)).thenReturn(Optional.of(URI.create("https://render-eu.worldofwarcraft.com/icon.jpg")));
        ItemIconController controller = new ItemIconController(resolver);

        // when
        var response = controller.icon(19019);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(response.getHeaders().getLocation()).isEqualTo(URI.create("https://render-eu.worldofwarcraft.com/icon.jpg"));
        assertThat(response.getHeaders().getCacheControl()).contains("max-age=2592000");
    }

    @Test
    void returnsNotFoundWhenIconCannotBeResolved() {
        // given
        BattleNetItemMediaResolver resolver = mock(BattleNetItemMediaResolver.class);
        when(resolver.resolveIconUrl(19019)).thenReturn(Optional.empty());
        ItemIconController controller = new ItemIconController(resolver);

        // when
        var response = controller.icon(19019);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
