package com.trading.backend.market;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.trading.backend.market.MarketDataService.Quote;

@RestController
@RequestMapping("/api/stocks")
public class MarketController {

    private final MarketDataService market;

    public MarketController(MarketDataService market) {
        this.market = market;
    }

    @GetMapping
    public List<Quote> stocks() {
        return market.quotes();
    }
}
