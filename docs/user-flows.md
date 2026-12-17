# User Flows and Data Flow (current code)

Describes what the app does today, step by step, from the user's side. It matches the code in `backend/` and `frontend/`. For the target design, see [architecture.md](architecture.md). For the system and process maps, see [system-map.md](system-map.md).

---

## 1. Main journey at a glance

```mermaid
sequenceDiagram
    autonumber
    actor U as Trader
    participant FE as React (browser)
    participant BE as Backend :8080
    participant DB as H2 in memory
    participant K as Kafka market.prices

    U->>FE: Register (name, email, password)
    FE->>BE: POST /api/auth/register
    BE->>DB: insert user, cash = 100000
    BE-->>FE: JWT token
    FE->>FE: save token in localStorage

    loop every 2 s
        BE->>BE: move prices (+/-0.5%)
        BE-)K: PriceUpdated x5 (if Kafka enabled)
        FE->>BE: GET /api/stocks
        BE-->>FE: 5 quotes from memory
    end

    U->>FE: Buy 10 AAPL
    FE->>BE: POST /api/orders
    BE->>DB: lock user row, debit cash, update position, insert order
    BE-->>FE: 201 order (FILLED)

    U->>FE: Open Portfolio
    FE->>BE: GET /api/portfolio, GET /api/orders
    BE->>DB: read cash, positions, orders
    BE-->>FE: portfolio with current values
```

---

## 2. Flow: Register

| Step | What happens |
|---|---|
| 1 | User picks "Create an account" on `/login` and fills in name, email, password |
| 2 | Frontend sends `POST /api/auth/register` |
| 3 | Backend validates: email format, password at least 8 characters, name not blank |
| 4 | Email is lowercased. If it already exists → **409** |
| 5 | Password is hashed with BCrypt. The plain password is never stored |
| 6 | Row inserted in `users` with cash balance **100,000.0000** |
| 7 | Backend returns a JWT (subject = email, valid 24 hours) |
| 8 | Frontend saves the token in localStorage and goes to `/stocks` |

**Data written:** `users` (insert). Browser localStorage (`trading.token`).

---

## 3. Flow: Log in

| Step | What happens |
|---|---|
| 1 | User enters email and password on `/login` |
| 2 | Frontend sends `POST /api/auth/login` |
| 3 | Backend finds the user by email and checks the password hash |
| 4 | Wrong email or password → **401** "Invalid email or password" |
| 5 | Correct → new JWT returned, frontend saves it and goes to `/stocks` |

**Data read:** `users`. **Data written:** browser localStorage only.

---

## 4. Flow: Stocks page (refreshes every 2 seconds)

| Step | What happens |
|---|---|
| 1 | Page calls `GET /api/stocks` with the token, every 2 seconds |
| 2 | Backend checks the token. Invalid or missing → **401** → frontend logs out |
| 3 | Backend returns the five quotes from memory: AAPL, MSFT, GOOGL, AMZN, TSLA |

**Data read:** prices in memory. **Nothing is saved.**

---

## 5. Flow: Place a buy order

```mermaid
flowchart TD
    A[User clicks Place buy order] --> B[POST /api/orders]
    B --> C{Token valid?}
    C -- no --> X1[401 - logged out]
    C -- yes --> D{Quantity >= 1 and side set?}
    D -- no --> X2[400]
    D -- yes --> E[Lock user row in users]
    E --> F[Read price from memory, total = price x qty]
    F --> G{Cash >= total?}
    G -- no --> X3[400 Insufficient cash - nothing changed]
    G -- yes --> H[Debit cash]
    H --> I[Update position, recalc average cost]
    I --> J[Insert order with status FILLED]
    J --> K[Commit transaction]
    K --> L[201 - page shows Bought 10 AAPL at ...]
```

**Data written, all in one transaction:**
- `users`: cash balance reduced by the total
- `positions`: shares increased, average cost recalculated
- `orders`: new row with status FILLED

**Kafka:** nothing. Orders don't publish events yet.

---

## 6. Flow: Place a sell order

Same as the buy flow, with two differences:
- If the user holds fewer shares than requested → **400** "Not enough shares to sell"
- On success: cash increased by the total, shares reduced. The position row stays, with quantity 0 (it's hidden from the portfolio view)

---

## 7. Flow: Portfolio and order history

| Step | What happens |
|---|---|
| 1 | Page calls `GET /api/portfolio` and `GET /api/orders` |
| 2 | Backend reads the user's cash, positions with quantity > 0, and the user's orders (newest first) |
| 3 | For each holding: current price from memory × quantity = market value. Profit or loss = market value − (average cost × quantity) |
| 4 | Returns cash, holdings value, total value, holdings, and order list |

**Data read:** `users`, `positions`, `orders`, and prices from memory.

Note: holdings values change every 2 seconds, even without any trades.

---

## 8. Flow: Background price updates

| Step | What happens |
|---|---|
| 1 | Every 2 seconds, each price moves by up to ±0.5% (never below $1.00) |
| 2 | For each symbol, the app publishes a `PriceTick` event inside the process |
| 3 | If `APP_KAFKA_ENABLED=true`, a `PriceUpdated` message goes to Kafka `market.prices`, keyed by symbol |
| 4 | Nothing consumes the topic yet |

Example message on the topic:
```json
{"eventId":"...","eventType":"PriceUpdated","occurredAt":"...","version":1,"symbol":"AAPL","price":190.19}
```

---

## 9. Failure cases

| What happens | Response | What the user sees |
|---|---|---|
| Wrong password | 401 | "Invalid email or password" |
| Email already registered | 409 | "Email is already registered" |
| Buy more than cash allows | 400 | "Insufficient cash for this order" |
| Sell more than owned | 400 | "Not enough shares to sell" |
| Unknown symbol | 404 | "Unknown symbol: XYZ" |
| Token missing or expired | 401 | Logged out, back to `/login` |
| Backend restarted | 401 on portfolio and orders | Logged out. Accounts are gone, so register again |
| Backend not running | No response | Error message on the page |

---

## 10. Things to know

- **The fill price is the server's price at the moment of the order.** It may differ from the price on screen a moment earlier.
- **Rejected orders aren't recorded.** The code defines a `REJECTED` status, but nothing writes it. A failed order leaves no trace.
- **A restart erases everything except the Kafka events.** Users, orders, and positions are lost. Only the price events stay on disk.
- **Only prices use Kafka today.** Orders, cash, and positions are direct database updates. Moving them onto Kafka is the main step of the Phase 4 split.
