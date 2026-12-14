import { useEffect, useState } from "react";

type HelloResponse = { message: string };

export default function App() {
  const [message, setMessage] = useState<string>("Loading...");

  useEffect(() => {
    fetch("/api/hello")
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json() as Promise<HelloResponse>;
      })
      .then((data) => setMessage(data.message))
      .catch((err: Error) => setMessage(`Backend not reachable: ${err.message}`));
  }, []);

  return (
    <main>
      <h1>Stock Trading Platform</h1>
      <p>{message}</p>
    </main>
  );
}
