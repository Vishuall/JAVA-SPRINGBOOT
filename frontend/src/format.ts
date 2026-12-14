export const money = (n: number): string =>
  n.toLocaleString("en-US", { style: "currency", currency: "USD" });

export const signed = (n: number): string => (n > 0 ? "+" : "") + money(n);
