package com.example.wowflipper.market.api;

import com.example.wowflipper.market.application.LowBuyoutOpportunityService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/market/low-buyout-opportunities")
@RequiredArgsConstructor
public class LowBuyoutOpportunityController {
    private final LowBuyoutOpportunityService opportunities;

    @GetMapping
    public LowBuyoutOpportunityService.LowBuyoutOpportunityPage findLatest(
            @RequestParam(defaultValue = "0") int page) {
        return opportunities.findLatest(page);
    }
}
