import { useEffect, useState } from "react";
import { api, ApiError, Order, Portfolio } from "../api";
import { money, signed } from "../format";

type Props = { onUnauthorized: () => void };

export default function PortfolioPage({ onUnauthorized }: Props) {
  const [portfolio, setPortfolio] = useState<Portfolio | null>(null);
  const [orders, setOrders] = useState<Order[]>([]);
  const [error, setError] = useState<string | null>(null);

  function refresh() {
    Promise.all([api.portfolio(), api.orders()])
      .then(([p, o]) => {
        setPortfolio(p);
        setOrders(o);
        setError(null);
      })
      .catch((err) => {
        if (err instanceof ApiError && err.status === 401) {
          onUnauthorized();
          return;
        }
        setError(err instanceof Error ? err.message : "Could not load portfolio");
      });
  }

  useEffect(() => {
    refresh();
    // refresh is stable enough for a one-time load on mount.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  if (error) return <main><p className="error">{error}</p></main>;
  if (!portfolio) return <main><p>Loading portfolio...</p></main>;

  return (
    <main>
      <h1>Portfolio</h1>

      <section className="summary">
        <div className="card"><span>Cash</span><strong>{money(portfolio.cashBalance)}</strong></div>
        <div className="card"><span>Holdings</span><strong>{money(portfolio.holdingsValue)}</strong></div>
        <div className="card"><span>Total</span><strong>{money(portfolio.totalValue)}</strong></div>
      </section>

      <button type="button" onClick={refresh}>Refresh</button>

      <h2>Holdings</h2>
      {portfolio.holdings.length === 0 ? (
        <p>No holdings yet. Place a buy order on the Stocks page.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Symbol</th>
              <th className="num">Qty</th>
              <th className="num">Avg cost</th>
              <th className="num">Price</th>
              <th className="num">Market value</th>
              <th className="num">P&amp;L</th>
            </tr>
          </thead>
          <tbody>
            {portfolio.holdings.map((h) => (
              <tr key={h.symbol}>
                <td>{h.symbol}</td>
                <td className="num">{h.quantity}</td>
                <td className="num">{money(h.avgCost)}</td>
                <td className="num">{money(h.currentPrice)}</td>
                <td className="num">{money(h.marketValue)}</td>
                <td className={"num " + (h.unrealizedPnl >= 0 ? "success" : "error")}>
                  {signed(h.unrealizedPnl)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <h2>Order history</h2>
      {orders.length === 0 ? (
        <p>No orders yet.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>When</th>
              <th>Side</th>
              <th>Symbol</th>
              <th className="num">Qty</th>
              <th className="num">Price</th>
              <th className="num">Total</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {orders.map((o) => (
              <tr key={o.id}>
                <td>{new Date(o.createdAt).toLocaleString()}</td>
                <td>{o.side}</td>
                <td>{o.symbol}</td>
                <td className="num">{o.quantity}</td>
                <td className="num">{money(o.executedPrice)}</td>
                <td className="num">{money(o.totalAmount)}</td>
                <td>{o.status}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </main>
  );
}
