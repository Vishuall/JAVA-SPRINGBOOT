import { FormEvent, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { api, tokenStore } from "../api";

type Props = { onLogin: () => void };

export default function LoginPage({ onLogin }: Props) {
  const [mode, setMode] = useState<"login" | "register">("login");
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const navigate = useNavigate();

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setBusy(true);
    try {
      const result =
        mode === "login"
          ? await api.login(email, password)
          : await api.register(email, password, fullName);
      tokenStore.set(result.token);
      onLogin();
      navigate("/stocks");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Something went wrong");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="narrow">
      <h1>{mode === "login" ? "Log in" : "Create account"}</h1>
      <form onSubmit={submit} className="card form">
        {mode === "register" && (
          <label>
            Full name
            <input value={fullName} onChange={(e) => setFullName(e.target.value)} required />
          </label>
        )}
        <label>
          Email
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </label>
        <label>
          Password (min 8 characters)
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            minLength={8}
            required
          />
        </label>
        {error && <p className="error">{error}</p>}
        <button type="submit" disabled={busy}>
          {busy ? "Please wait..." : mode === "login" ? "Log in" : "Register"}
        </button>
      </form>
      {mode === "login" && (
        <p>
          <Link to="/forgot-password">Forgot password?</Link>
        </p>
      )}
      <p>
        {mode === "login" ? "New here? " : "Already have an account? "}
        <button
          type="button"
          className="link"
          onClick={() => {
            setError(null);
            setMode(mode === "login" ? "register" : "login");
          }}
        >
          {mode === "login" ? "Create an account" : "Log in"}
        </button>
      </p>
    </main>
  );
}
