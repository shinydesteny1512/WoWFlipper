package com.example.wowflipper.flip.api;

import com.example.wowflipper.flip.application.FlipService;
import com.example.wowflipper.flip.domain.FlipCriteria;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/flips")
@RequiredArgsConstructor
public class FlipController {
    private final FlipService flips;

    @GetMapping
    public FlipService.FlipPage findFlips(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestParam(defaultValue = "false") boolean includeRisky
    ) {
        return flips.findFlips(page, size, includeRisky);
    }

    @GetMapping("/criteria")
    public FlipCriteria criteria() {
        return flips.criteria();
    }
}
