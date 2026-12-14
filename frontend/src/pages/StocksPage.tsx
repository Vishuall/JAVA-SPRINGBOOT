import { FormEvent, useEffect, useState } from "react";
import { api, ApiError, Quote, Side } from "../api";
import { money } from "../format";

type Props = { onUnauthorized: () => void };

export default function StocksPage({ onUnauthorized }: Props) {
  const [quotes, setQuotes] = useState<Quote[]>([]);
  const [symbol, setSymbol] = useState("AAPL");
  const [side, setSide] = useState<Side>("BUY");
  const [quantity, setQuantity] = useState(1);
  const [message, setMessage] = useState<{ kind: "ok" | "error"; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  // Refresh prices every 2 seconds, matching the backend's price tick.
  useEffect(() => {
    let cancelled = false;
    const load = () =>
      api
        .stocks()
        .then((q) => !cancelled && setQuotes(q))
        .catch((err) => {
          if (err instanceof ApiError && err.status === 401) onUnauthorized();
        });
    load();
    const id = setInterval(load, 2000);
    return () => {
      cancelled = true;
      clearInterval(id);
    };
  }, [onUnauthorized]);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setMessage(null);
    setBusy(true);
    try {
      const order = await api.placeOrder(symbol, side, quantity);
      setMessage({
        kind: "ok",
        text: `${order.side === "BUY" ? "Bought" : "Sold"} ${order.quantity} ${order.symbol} at ${money(
          order.executedPrice,
        )} (total ${money(order.totalAmount)})`,
      });
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) {
        onUnauthorized();
        return;
      }
      setMessage({ kind: "error", text: err instanceof Error ? err.message : "Order failed" });
    } finally {
      setBusy(false);
    }
  }

  return (
    <main>
      <h1>Stocks</h1>

      <table>
        <thead>
          <tr>
            <th>Symbol</th>
            <th>Name</th>
            <th className="num">Price</th>
          </tr>
        </thead>
        <tbody>
          {quotes.map((q) => (
            <tr key={q.symbol} className={q.symbol === symbol ? "selected" : ""} onClick={() => setSymbol(q.symbol)}>
              <td>{q.symbol}</td>
              <td>{q.name}</td>
              <td className="num">{money(q.price)}</td>
            </tr>
          ))}
        </tbody>
      </table>

      <form onSubmit={submit} className="card order-form">
        <h2>Place a market order</h2>
        <p>
          Symbol: <strong>{symbol}</strong>
        </p>
        <div className="row">
          <label>
            Side
            <select value={side} onChange={(e) => setSide(e.target.value as Side)}>
              <option value="BUY">Buy</option>
              <option value="SELL">Sell</option>
            </select>
          </label>
          <label>
            Quantity
            <input
              type="number"
              min={1}
              value={quantity}
              onChange={(e) => setQuantity(Number(e.target.value))}
              required
            />
          </label>
          <button type="submit" disabled={busy || quantity < 1}>
            {busy ? "Placing..." : `Place ${side.toLowerCase()} order`}
          </button>
        </div>
        {message && <p className={message.kind === "ok" ? "success" : "error"}>{message.text}</p>}
      </form>
    </main>
  );
}
