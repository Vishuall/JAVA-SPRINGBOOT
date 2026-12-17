import { FormEvent, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { api } from "../api";

export default function ResetPasswordPage() {
  const [params] = useSearchParams();
  const token = params.get("token") ?? "";
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [done, setDone] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    if (password !== confirm) {
      setError("The two passwords do not match");
      return;
    }
    setBusy(true);
    try {
      await api.confirmPasswordReset(token, password);
      setDone(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Something went wrong");
    } finally {
      setBusy(false);
    }
  }

  if (!token) {
    return (
      <main className="narrow">
        <h1>Reset password</h1>
        <p className="error">This page needs a reset link from your email or the backend log.</p>
        <Link to="/forgot-password">Request a new link</Link>
      </main>
    );
  }

  if (done) {
    return (
      <main className="narrow">
        <h1>Password changed</h1>
        <div className="card">
          <p>You can now log in with your new password.</p>
          <Link to="/login">Go to log in</Link>
        </div>
      </main>
    );
  }

  return (
    <main className="narrow">
      <h1>Choose a new password</h1>
      <form onSubmit={submit} className="card form">
        <label>
          New password (min 8 characters)
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            minLength={8}
            required
          />
        </label>
        <label>
          Confirm new password
          <input
            type="password"
            value={confirm}
            onChange={(e) => setConfirm(e.target.value)}
            minLength={8}
            required
          />
        </label>
        {error && <p className="error">{error}</p>}
        <button type="submit" disabled={busy}>
          {busy ? "Saving..." : "Set new password"}
        </button>
      </form>
    </main>
  );
}
