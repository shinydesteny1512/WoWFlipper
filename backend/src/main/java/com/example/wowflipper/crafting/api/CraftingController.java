package com.example.wowflipper.crafting.api;

import com.example.wowflipper.crafting.application.CraftingFlipService;
import com.example.wowflipper.crafting.application.BlizzardRecipeCatalogSyncService;
import com.example.wowflipper.crafting.application.CraftingCatalogSyncMonitor;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.List;

@RestController
@RequestMapping("/api/crafting")
@RequiredArgsConstructor
public class CraftingController {
    private final CraftingFlipService crafting;
    private final BlizzardRecipeCatalogSyncService catalogSync;

    @GetMapping("/professions")
    public List<CraftingFlipService.Profession> professions() {
        return crafting.professions();
    }

    @PostMapping("/catalog/sync")
    public CraftingCatalogSyncMonitor.SyncProgress syncCatalog(@RequestBody Collection<Integer> professionIds) {
        return catalogSync.start(professionIds);
    }

    @GetMapping("/catalog/sync/status")
    public CraftingCatalogSyncMonitor.SyncProgress catalogSyncStatus() {
        return catalogSync.status();
    }

    @GetMapping("/flips")
    public CraftingFlipService.CraftingPage flips(
            @RequestParam(required = false) List<Integer> professionIds,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return crafting.flips(professionIds, page, size);
    }
}
