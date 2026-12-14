package com.trading.backend.market;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Simulated market data. Prices random-walk every 2 seconds.
 * In Phase 4 this becomes the market-data-service and publishes to Kafka.
 */
@Service
public class MarketDataService {

    public record Quote(String symbol, String name, BigDecimal price) { }

    private record Instrument(String symbol, String name, String basePrice) { }

    private static final List<Instrument> INSTRUMENTS = List.of(
        new Instrument("AAPL", "Apple Inc.", "190.00"),
        new Instrument("MSFT", "Microsoft Corp.", "410.00"),
        new Instrument("GOOGL", "Alphabet Inc.", "165.00"),
        new Instrument("AMZN", "Amazon.com Inc.", "180.00"),
        new Instrument("TSLA", "Tesla Inc.", "250.00"));

    private final Map<String, BigDecimal> prices = new ConcurrentHashMap<>();

    public MarketDataService() {
        INSTRUMENTS.forEach(i -> prices.put(i.symbol(), new BigDecimal(i.basePrice())));
    }

    @Scheduled(fixedRate = 2000)
    void tick() {
        prices.replaceAll((symbol, price) -> {
            double move = (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.01; // +/- 0.5%
            BigDecimal next = price.multiply(BigDecimal.valueOf(1 + move)).setScale(2, RoundingMode.HALF_UP);
            return next.compareTo(BigDecimal.ONE) < 0 ? BigDecimal.ONE : next;
        });
    }

    public List<Quote> quotes() {
        return INSTRUMENTS.stream()
            .map(i -> new Quote(i.symbol(), i.name(), prices.get(i.symbol())))
            .toList();
    }

    public BigDecimal priceOf(String symbol) {
        BigDecimal price = prices.get(symbol);
        if (price == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown symbol: " + symbol);
        }
        return price;
    }
}
