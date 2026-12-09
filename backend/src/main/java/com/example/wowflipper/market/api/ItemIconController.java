package com.example.wowflipper.market.api;

import com.example.wowflipper.market.infrastructure.BattleNetItemMediaResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Duration;

@RestController
@RequestMapping("/api/item-icons")
@RequiredArgsConstructor
public class ItemIconController {
    private final BattleNetItemMediaResolver mediaResolver;

    @GetMapping("/{itemId}")
    public ResponseEntity<Void> icon(@PathVariable int itemId) {
        return mediaResolver.resolveIconUrl(itemId)
                .map(this::redirectToIcon)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private ResponseEntity<Void> redirectToIcon(URI iconUrl) {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(iconUrl)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .build();
    }
}
