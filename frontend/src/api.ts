// All calls to the Spring Boot backend. In dev, Vite forwards /api to localhost:8080.

export type Quote = { symbol: string; name: string; price: number };

export type Holding = {
  symbol: string;
  quantity: number;
  avgCost: number;
  currentPrice: number;
  marketValue: number;
  unrealizedPnl: number;
};

export type Portfolio = {
  cashBalance: number;
  holdingsValue: number;
  totalValue: number;
  holdings: Holding[];
};

export type Side = "BUY" | "SELL";

export type Order = {
  id: number;
  symbol: string;
  side: Side;
  quantity: number;
  executedPrice: number;
  totalAmount: number;
  status: string;
  createdAt: string;
};

export type AuthResult = { token: string; email: string; fullName: string };

const TOKEN_KEY = "trading.token";

export const tokenStore = {
  get: (): string | null => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

export class ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = { "Content-Type": "application/json" };
  const token = tokenStore.get();
  if (token) headers["Authorization"] = `Bearer ${token}`;

  const res = await fetch(path, { ...init, headers: { ...headers, ...(init.headers as Record<string, string>) } });
  if (!res.ok) {
    let message = `Request failed (${res.status})`;
    try {
      const body = (await res.json()) as { message?: string };
      if (body.message) message = body.message;
    } catch {
      // No JSON body; keep the generic message.
    }
    throw new ApiError(res.status, message);
  }
  // 202 and 204 responses have no body.
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export const api = {
  login: (email: string, password: string) =>
    request<AuthResult>("/api/auth/login", { method: "POST", body: JSON.stringify({ email, password }) }),

  register: (email: string, password: string, fullName: string) =>
    request<AuthResult>("/api/auth/register", {
      method: "POST",
      body: JSON.stringify({ email, password, fullName }),
    }),

  requestPasswordReset: (email: string) =>
    request<void>("/api/auth/password-reset/request", { method: "POST", body: JSON.stringify({ email }) }),

  confirmPasswordReset: (token: string, newPassword: string) =>
    request<void>("/api/auth/password-reset/confirm", {
      method: "POST",
      body: JSON.stringify({ token, newPassword }),
    }),

  stocks: () => request<Quote[]>("/api/stocks"),

  placeOrder: (symbol: string, side: Side, quantity: number) =>
    request<Order>("/api/orders", { method: "POST", body: JSON.stringify({ symbol, side, quantity }) }),

  orders: () => request<Order[]>("/api/orders"),

  portfolio: () => request<Portfolio>("/api/portfolio"),
};
