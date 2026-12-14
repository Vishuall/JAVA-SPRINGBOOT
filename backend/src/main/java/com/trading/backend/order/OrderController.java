package com.trading.backend.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.trading.backend.auth.UserAccountRepository;
import com.trading.backend.order.OrderService.PlaceOrderRequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    public record PlaceOrderBody(
        @NotBlank String symbol,
        @NotNull Order.Side side,
        int quantity) { }

    public record OrderView(
        Long id,
        String symbol,
        Order.Side side,
        int quantity,
        BigDecimal executedPrice,
        BigDecimal totalAmount,
        Order.Status status,
        Instant createdAt) {

        static OrderView from(Order o) {
            return new OrderView(o.getId(), o.getSymbol(), o.getSide(), o.getQuantity(),
                o.getExecutedPrice(), o.getTotalAmount(), o.getStatus(), o.getCreatedAt());
        }
    }

    private final OrderService orderService;
    private final OrderRepository orders;
    private final UserAccountRepository users;

    public OrderController(OrderService orderService, OrderRepository orders, UserAccountRepository users) {
        this.orderService = orderService;
        this.orders = orders;
        this.users = users;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderView place(Authentication auth, @Valid @RequestBody PlaceOrderBody body) {
        Order order = orderService.place(auth.getName(),
            new PlaceOrderRequest(body.symbol(), body.side(), body.quantity()));
        return OrderView.from(order);
    }

    @GetMapping
    public List<OrderView> myOrders(Authentication auth) {
        Long userId = users.findByEmail(auth.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED))
            .getId();
        return orders.findByUserIdOrderByCreatedAtDesc(userId).stream().map(OrderView::from).toList();
    }
}
