# Architecture: Stock Trading Platform (Phase 2)

Status: **draft for review.** The decisions marked *(default)* are the recommended choices we will build with unless you change them.

---

## 1. System context

```mermaid
flowchart LR
    user([Trader in browser])
    subgraph Client
        web[React SPA]
    end
    subgraph Edge
        gw[API Gateway]
    end
    subgraph Services
        us[user-service]
        md[market-data-service]
        os[order-service<br/>orders + execution]
        ws[wallet-service]
        ps[portfolio-service]
        ns[notification-service]
    end
    kafka{{Kafka}}
    user --> web
    web -- "REST + WebSocket" --> gw
    gw --> us
    gw --> os
    gw --> ws
    gw --> ps
    web -- "WebSocket (prices, order updates)" --> ns
    md -- "PriceUpdated" --> kafka
    os <-->|events| kafka
    ws <-->|events| kafka
    ps <-->|events| kafka
    ns <-->|events| kafka
```

---

## 2. Services and what they own

Rule: **each service owns its data.** Other services never read its tables. They use its REST API or its events.

| Service | Responsibility | Owns (database) | Talks to |
|---|---|---|---|
| `api-gateway` | Single entry point, routes requests, validates JWT, rate limits | none | all services (REST) |
| `user-service` | Register, log in, issue JWT, user profile | `users_db`: users, credentials, roles | gateway |
| `market-data-service` | Produces stock prices (simulated), keeps latest price per symbol | `market_db`: symbols, latest prices, price history | publishes `market.prices` |
| `order-service` | Accepts orders, validates them, matches them against prices, tracks order status | `orders_db`: orders, order_events, outbox | consumes `market.prices`, `wallet.events`; publishes `orders.events` |
| `wallet-service` | Cash balance, reserves funds for pending orders, debits and credits on fills | `wallet_db`: accounts, ledger entries (append-only), reservations | consumes `orders.events`; publishes `wallet.events` |
| `portfolio-service` | Holdings per user per symbol, average cost, realized and unrealized P&L | `portfolio_db`: positions, trades | consumes `orders.events`, `market.prices` |
| `notification-service` | Pushes live updates to the browser; sends alerts | none (stateless; optional `notify_db` later) | consumes `orders.events`, `market.prices`; WebSocket to browser |

### Why `order-service` includes matching (default)

Matching is a separate concern, but at this stage it is a few rules: a market order fills at the latest price, and a limit order fills when the price crosses its limit. We keep it inside `order-service` as an `execution` module. We split it into its own service only if it grows (for example, a real order book). This keeps the number of moving parts down while you learn.

---

## 3. Kafka topics

Naming: `<domain>.<event-group>`. Every event carries `eventId` (UUID), `eventType`, `occurredAt`, `version`, and the payload.

| Topic | Producer | Consumers | Key (partition by) | Purpose |
|---|---|---|---|---|
| `market.prices` | market-data-service | portfolio-service, order-service (execution), notification-service | `symbol` | Price ticks. Keying by symbol keeps each symbol's ticks in order. |
| `orders.events` | order-service | wallet-service, portfolio-service, notification-service | `userId` | `OrderPlaced`, `OrderFilled`, `OrderRejected`, `OrderCancelled`. Keying by user keeps a user's order history in order. |
| `wallet.events` | wallet-service | order-service | `userId` | `FundsReserved`, `FundsRejected`, `FundsReleased` |

Dead-letter topics: each consumer sends messages it cannot process after retries to `<topic>.DLT`.

Partitions: start with 6 per topic for local work. Consumer groups: one group per service (for example, `wallet-service-group`), so each event is processed once per service.

---

## 4. Main flow: placing a buy order

This is a **saga** (a sequence of local transactions with compensation on failure). There is no distributed transaction across services.

```mermaid
sequenceDiagram
    autonumber
    actor U as Trader (React)
    participant GW as API Gateway
    participant OS as order-service
    participant K as Kafka
    participant WS as wallet-service
    participant PS as portfolio-service
    participant NS as notification-service

    U->>GW: POST /api/orders (JWT)
    GW->>OS: forward request
    Note over OS: One DB transaction:<br/>insert order (PENDING)<br/>+ insert outbox row
    OS-->>U: 202 Accepted {orderId, status: PENDING}
    OS-)K: OrderPlaced (outbox relay)
    K-)WS: OrderPlaced
    alt enough cash
        Note over WS: Reserve funds (idempotent on orderId)
        WS-)K: FundsReserved
    else not enough cash
        WS-)K: FundsRejected
    end
    K-)OS: FundsReserved / FundsRejected
    alt reserved
        Note over OS: Execution: fill at latest price<br/>(market) or check limit
        OS-)K: OrderFilled
        K-)WS: OrderFilled → convert reservation to debit
        K-)PS: OrderFilled → update holdings
        K-)NS: OrderFilled → push to browser
    else rejected
        Note over OS: status = REJECTED
        OS-)K: OrderRejected
        K-)NS: OrderRejected → push to browser
    end
```

**Failure handling**
- **Insufficient funds:** `FundsRejected` moves the order to `REJECTED`. Nothing needs undoing.
- **Failure after reservation** (for example, no price for the symbol): `order-service` publishes `OrderRejected`, and `wallet-service` releases the reservation. This compensating step is required.
- **Duplicate messages:** every consumer stores processed `eventId`s, so processing the same event twice has no effect.

---

## 5. Data rules

1. **Database per service.** In local Docker Compose we run one PostgreSQL container with one database per service. In AWS we start with one RDS instance using separate databases, and move to separate instances only if a service needs its own scaling.
2. **Outbox pattern.** A service that saves data and publishes an event writes both in one DB transaction (the event goes into an `outbox` table). A relay then sends it to Kafka. This prevents "saved but never published" bugs.
3. **Money is never a `double`.** Use `BigDecimal` in Java and `NUMERIC(19,4)` in PostgreSQL.
4. **Wallet ledger is append-only.** Balances are derived from ledger entries, so every change is traceable.
5. **Timestamps in UTC** (`timestamptz` in PostgreSQL).

---

## 6. Security (default)

- `user-service` issues JWTs. The gateway and each service validate them (Spring Security resource server).
- Services are not exposed publicly. Only the gateway is.
- Secrets come from environment variables locally and from AWS Secrets Manager later. Nothing secret is committed to git.

---

## 7. Real-time updates to the browser (default)

- Prices and order updates reach the browser over WebSocket (STOMP) from `notification-service`.
- Until that exists (Phase 4), the React app polls the REST API. The polling code will be replaced, not thrown away.

---

## 8. Build order mapping to the roadmap

| Roadmap phase | What we build from this design |
|---|---|
| 3 (monolith MVP) | All modules in one Spring Boot app, using the same package boundaries as the services below |
| 4 (microservices) | Split in this order: market-data → order → wallet → portfolio → notification → gateway |
| 5 (database scaling) | Indexes and partitioning on `market` price history, `orders`, and the wallet ledger |

Keeping package boundaries in the monolith means splitting it later is mostly moving code, not rewriting it.

---

## 9. Open decisions (need your confirmation)

| # | Question | Default we will use |
|---|---|---|
| 1 | Real or simulated market data? | Simulated (free, predictable, good for learning) |
| 2 | Matching engine: price rules or order book? | Price rules (market and limit orders) |
| 3 | Auth: our own JWT or AWS Cognito? | Our own JWT; Cognito can be evaluated in Phase 8 |
| 4 | Repo layout: monorepo or one repo per service? | Monorepo (current layout) |
| 5 | Matching inside order-service or separate service? | Inside order-service (module) |
| 6 | One PostgreSQL instance with multiple databases locally? | Yes, to keep local resource use low |

Reply with any changes to these defaults. Once they're confirmed, Phase 2 is done and Phase 3 starts.
