package com.example.wowflipper.crafting.api;

import com.example.wowflipper.crafting.application.CraftingFlipService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/crafting")
@RequiredArgsConstructor
public class CraftingController {
    private final CraftingFlipService crafting;

    @GetMapping("/professions")
    public List<CraftingFlipService.Profession> professions() {
        return crafting.professions();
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
