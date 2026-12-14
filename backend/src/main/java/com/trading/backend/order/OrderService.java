package com.trading.backend.order;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.trading.backend.auth.UserAccount;
import com.trading.backend.auth.UserAccountRepository;
import com.trading.backend.market.MarketDataService;
import com.trading.backend.order.Order.Side;
import com.trading.backend.order.Order.Status;
import com.trading.backend.portfolio.Position;
import com.trading.backend.portfolio.PositionRepository;

/**
 * Places market orders. A market order fills immediately at the current price.
 * Everything happens in one transaction: cash or shares, position, and the order record.
 * In Phase 4 this is split into an event-driven saga across services.
 */
@Service
public class OrderService {

    public record PlaceOrderRequest(String symbol, Side side, int quantity) { }

    private final UserAccountRepository users;
    private final PositionRepository positions;
    private final OrderRepository orders;
    private final MarketDataService market;

    public OrderService(UserAccountRepository users, PositionRepository positions,
                        OrderRepository orders, MarketDataService market) {
        this.users = users;
        this.positions = positions;
        this.orders = orders;
        this.market = market;
    }

    @Transactional
    public Order place(String email, PlaceOrderRequest req) {
        if (req.quantity() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be at least 1");
        }
        if (req.side() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Side must be BUY or SELL");
        }
        String symbol = req.symbol() == null ? "" : req.symbol().trim().toUpperCase();

        // Lock the user row first, so concurrent orders for this user run one at a time.
        UserAccount user = users.findByEmailForUpdate(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        BigDecimal price = market.priceOf(symbol);
        int qty = req.quantity();
        BigDecimal total = price.multiply(BigDecimal.valueOf(qty)).setScale(4, RoundingMode.HALF_UP);

        if (req.side() == Side.BUY) {
            if (user.getCashBalance().compareTo(total) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Insufficient cash for this order");
            }
            user.debit(total);
            Position position = positions.findByUserIdAndSymbol(user.getId(), symbol)
                .orElseGet(() -> new Position(user.getId(), symbol));
            position.buy(qty, price);
            positions.save(position);
        } else {
            Position position = positions.findByUserIdAndSymbol(user.getId(), symbol)
                .filter(p -> p.getQuantity() >= qty)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not enough shares to sell"));
            position.sell(qty);
            positions.save(position);
            user.credit(total);
        }

        return orders.save(new Order(user.getId(), symbol, req.side(), qty, price, total, Status.FILLED));
    }
}
