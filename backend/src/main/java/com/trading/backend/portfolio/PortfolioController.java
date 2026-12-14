package com.trading.backend.portfolio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.trading.backend.auth.UserAccount;
import com.trading.backend.auth.UserAccountRepository;
import com.trading.backend.market.MarketDataService;

@RestController
@RequestMapping("/api/portfolio")
public class PortfolioController {

    public record HoldingView(
        String symbol,
        int quantity,
        BigDecimal avgCost,
        BigDecimal currentPrice,
        BigDecimal marketValue,
        BigDecimal unrealizedPnl) { }

    public record PortfolioView(
        BigDecimal cashBalance,
        BigDecimal holdingsValue,
        BigDecimal totalValue,
        List<HoldingView> holdings) { }

    private final UserAccountRepository users;
    private final PositionRepository positions;
    private final MarketDataService market;

    public PortfolioController(UserAccountRepository users, PositionRepository positions, MarketDataService market) {
        this.users = users;
        this.positions = positions;
        this.market = market;
    }

    @GetMapping
    public PortfolioView portfolio(Authentication auth) {
        UserAccount user = users.findByEmail(auth.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        List<HoldingView> holdings = positions
            .findByUserIdAndQuantityGreaterThanOrderBySymbolAsc(user.getId(), 0)
            .stream()
            .map(p -> {
                BigDecimal price = market.priceOf(p.getSymbol());
                BigDecimal qty = BigDecimal.valueOf(p.getQuantity());
                BigDecimal value = price.multiply(qty).setScale(4, RoundingMode.HALF_UP);
                BigDecimal cost = p.getAvgCost().multiply(qty).setScale(4, RoundingMode.HALF_UP);
                return new HoldingView(p.getSymbol(), p.getQuantity(), p.getAvgCost(), price, value, value.subtract(cost));
            })
            .toList();

        BigDecimal holdingsValue = holdings.stream()
            .map(HoldingView::marketValue)
            .reduce(BigDecimal.ZERO.setScale(4), BigDecimal::add);

        return new PortfolioView(
            user.getCashBalance(),
            holdingsValue,
            user.getCashBalance().add(holdingsValue),
            holdings);
    }
}
