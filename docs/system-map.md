# System Map: what runs today vs. where we're heading

Last updated: 2026-12-17. Current state is on your Windows PC. Target state is the Phase 4 design in [architecture.md](architecture.md).

---

## 1. Running today (local PC)

| Piece | Where it lives | Port | How it starts | Status |
|---|---|---|---|---|
| Kafka broker 4.4.0 (KRaft, single node) | `C:\dev\kafka` | 9092 | `C:\dev\kafka\start-kafka.cmd` (own window) | Running |
| Kafka data (topics, logs) | `C:\dev\kafka\data` | none | created by the broker | ~1 GB, mostly preallocated |
| Kafka logs | `C:\dev\kafka\logs` | none | older broker output only | |
| Trading backend (Spring Boot) | `C:\Users\vishal8\Downloads\JAVA SPRINGBOOT\backend` | 8080 | `C:\dev\backend\start-backend.cmd` (own window) | Running, Kafka publishing ON |
| React frontend (Vite dev server) | `...\JAVA SPRINGBOOT\frontend` | 5173 | `npm run dev` in `frontend` | Start it yourself when needed |
| Maven 3.9.16 | `C:\Users\vishal8\Downloads\apache-maven-3.9.16-bin\...` | none | on the `Path` | Works; not yet moved to `C:\tools` |
| Git repo | `...\JAVA SPRINGBOOT` → GitHub `Vishuall/JAVA-SPRINGBOOT` | none | n/a | Clean, pushed |

Ports in use: **8080** backend, **9092** Kafka, **5173** frontend. Keep **8081/8082** free for test copies.

---

## 2. Data map (what holds what)

| Data | Holds | Where stored | Survives restart? |
|---|---|---|---|
| `users` | accounts, password hash, cash balance | H2 in memory (backend) | **No** |
| `orders` | every buy/sell and its price | H2 in memory | **No** |
| `positions` | shares held per user and symbol | H2 in memory | **No** |
| `market.prices` topic | every `PriceUpdated` event, keyed by symbol | Kafka `C:\dev\kafka\data` | Yes (until deleted) |
| Simulated prices | latest price per symbol | backend memory (`MarketDataService`) | No |

Rule for now: H2 is for development only. PostgreSQL comes in Phase 5.

---

## 3. Process map: what happens today

```mermaid
flowchart LR
    browser([Browser])
    vite[Vite dev server :5173]
    subgraph backend [Backend :8080 - one Spring Boot app]
        sec[Security: JWT check]
        ctl[Controllers: auth, stocks, orders, portfolio]
        svc[OrderService: one transaction]
        mkt[MarketDataService: random prices every 2s]
        pub[PriceEventPublisher]
    end
    h2[(H2 in memory: users, orders, positions)]
    kafka{{Kafka :9092 - topic market.prices}}
    browser -->|/api via proxy| vite --> sec --> ctl
    ctl --> svc --> h2
    mkt -->|PriceTick event| pub -->|PriceUpdated| kafka
    kafka -. no consumer yet .-> nobody[(nothing reads it yet)]
```

What this means:
- **Orders do not go through Kafka yet.** A buy order is a direct method call that updates H2 in one transaction.
- **Prices go to Kafka, but nothing reads them.** The topic only fills up. The first consumer will read it.

---

## 4. Target process map (Phase 4)

Each box becomes its own service with its own database. Events move through Kafka.

```mermaid
flowchart LR
    browser([Browser]) --> gw[API Gateway]
    gw --> us[user-service]
    gw --> os[order-service]
    gw --> ps[portfolio-service]
    gw --> ws[wallet-service]
    md[market-data-service] -->|market.prices| kafka{{Kafka}}
    os -->|orders.events| kafka
    kafka -->|orders.events| ws
    ws -->|wallet.events| kafka
    kafka -->|wallet.events| os
    kafka -->|orders.events| ps
    kafka -->|market.prices| os
    kafka -->|market.prices| ps
    kafka -->|orders.events| ns[notification-service]
```

Order flow in the target (buy):
1. Browser sends `POST /api/orders` through the gateway.
2. `order-service` saves the order as PENDING and writes an `OrderPlaced` event in the same transaction (outbox).
3. `wallet-service` reserves the cash and emits `FundsReserved` or `FundsRejected`.
4. `order-service` fills the order at the current price and emits `OrderFilled` (or `OrderRejected`).
5. `portfolio-service` updates holdings and `notification-service` tells the browser.

---

## 5. Gap: today vs. target

| Piece | Today | Target | Next step |
|---|---|---|---|
| Market data | In-process, publishes to Kafka | `market-data-service` on its own | Phase 4, step 1 (done: publishing) |
| Price consumer | None | `portfolio` and `order` read prices | **Next: first consumer service** |
| Orders | Direct method call, one DB | `order-service` + events | Phase 4, step 2 |
| Wallet | Cash column on `users` | `wallet-service` with ledger | Phase 4, step 3 |
| Portfolio | Table in the same H2 | `portfolio-service` | Phase 4, step 3 |
| Database | H2 in memory | PostgreSQL per service | Phase 5 (needs Postgres zip) |
| Containers | None (Docker blocked) | One image per service | Phase 6 (needs Docker or GitHub Actions) |

---

## 6. Everyday commands (Windows)

Start in this order:
1. Kafka: double-click `C:\dev\kafka\start-kafka.cmd` (or run it). Wait for "Kafka Server started".
2. Backend: double-click `C:\dev\backend\start-backend.cmd`. Wait for "Started BackendApplication".
3. Frontend: `cd "...\JAVA SPRINGBOOT\frontend"` then `npm run dev`. Open http://localhost:5173.

Stop: close the Kafka and backend windows (or Ctrl+C in each). Then `npm run dev` stops with Ctrl+C.

Check Kafka has events (run in a PowerShell window):
```
cd C:\dev\kafka
java -cp "libs/*" org.apache.kafka.tools.consumer.ConsoleConsumer --bootstrap-server localhost:9092 --topic market.prices --max-messages 3
```

---

## 7. Known issues to remember

- Kafka `.bat` scripts fail on Windows (command line too long), so the start script calls Java directly.
- Don't run the Kafka storage format command again. It would reject the existing data.
- If Kafka is off and the backend has `APP_KAFKA_ENABLED=true`, the first publish can hang for up to a minute. Start Kafka first.
- Accounts and orders are lost when the backend restarts. Register again after a restart.
