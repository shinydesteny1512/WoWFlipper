package com.example.wowflipper.market.api;

import com.example.wowflipper.market.application.MarketQueryService;
import com.example.wowflipper.market.application.MarketQueryService.ItemPage;
import com.example.wowflipper.market.application.MarketQueryService.ItemGroupPage;
import com.example.wowflipper.market.domain.MarketCategory;
import com.example.wowflipper.market.domain.MarketItem;
import com.example.wowflipper.market.domain.PriceHistoryPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MarketController {
    private final MarketQueryService market;

    @GetMapping("/market/categories")
    public List<MarketCategory> categories() {
        return market.categories();
    }

    @GetMapping("/items")
    public ItemPage items(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer classId,
            @RequestParam(required = false) Integer subclassId,
            @RequestParam(defaultValue = "name") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        return market.items(q, classId, subclassId, sort, page, size);
    }

    @GetMapping("/item-groups")
    public ItemGroupPage itemGroups(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer classId,
            @RequestParam(required = false) Integer subclassId,
            @RequestParam(defaultValue = "name") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        return market.itemGroups(q, classId, subclassId, sort, page, size);
    }

    @GetMapping("/items/{itemKey}")
    public MarketItem item(@PathVariable String itemKey) {
        return market.item(itemKey);
    }

    @GetMapping("/items/{itemKey}/history")
    public List<PriceHistoryPoint> history(@PathVariable String itemKey) {
        return market.history(itemKey);
    }
}
