import { FormEvent, useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../api";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setBusy(true);
    try {
      await api.requestPasswordReset(email);
      setSent(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Something went wrong");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="narrow">
      <h1>Reset password</h1>
      {sent ? (
        <div className="card">
          <p>
            If an account exists for that email, a reset link has been sent. The link expires in 30 minutes.
          </p>
          <p className="hint">
            Development mode: the link is printed in the backend log window, not emailed.
          </p>
          <Link to="/login">Back to log in</Link>
        </div>
      ) : (
        <form onSubmit={submit} className="card form">
          <label>
            Email
            <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
          </label>
          {error && <p className="error">{error}</p>}
          <button type="submit" disabled={busy}>
            {busy ? "Please wait..." : "Send reset link"}
          </button>
          <Link to="/login">Back to log in</Link>
        </form>
      )}
    </main>
  );
}
