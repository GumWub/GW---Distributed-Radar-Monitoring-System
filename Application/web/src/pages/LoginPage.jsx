import { useState } from "react";
import { login } from "../services/api.js";

function RadarMark() {
  return (
    <svg viewBox="0 0 64 64" aria-hidden="true" className="brand-mark">
      <circle cx="32" cy="32" r="26" />
      <circle cx="32" cy="32" r="17" />
      <circle cx="32" cy="32" r="8" />
      <path d="M32 32 51 15" />
      <circle className="brand-mark__dot" cx="32" cy="32" r="3" />
    </svg>
  );
}

export default function LoginPage({ onLogin }) {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setError("");
    setIsSubmitting(true);

    try {
      const session = await login(username, password);
      onLogin(session);
    } catch (loginError) {
      setError(loginError.message || "Unable to sign in. Please try again.");
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <main className="login-shell">
      <section className="login-panel" aria-labelledby="login-title">
        <div className="login-brand">
          <RadarMark />
          <span className="eyebrow">RADAR MONITORING</span>
        </div>
        <h1 id="login-title">Welcome back</h1>
        <p className="login-description">Sign in to monitor your radar network.</p>

        <form className="login-form" onSubmit={handleSubmit}>
          <label htmlFor="login-id">ID</label>
          <input
            autoComplete="username"
            autoFocus
            id="login-id"
            name="username"
            onChange={(event) => setUsername(event.target.value)}
            placeholder="Enter your ID"
            required
            value={username}
          />

          <label htmlFor="login-password">Password</label>
          <input
            autoComplete="current-password"
            id="login-password"
            name="password"
            onChange={(event) => setPassword(event.target.value)}
            placeholder="Enter your password"
            required
            type="password"
            value={password}
          />

          {error && (
            <p className="form-error" role="alert">
              {error}
            </p>
          )}

          <button className="button button--primary login-submit" disabled={isSubmitting} type="submit">
            {isSubmitting ? "Signing in…" : "Sign in"}
          </button>
        </form>

        <p className="login-footnote">Authorized access only</p>
      </section>
      <div className="login-aside" aria-hidden="true">
        <div className="login-aside__grid" />
        <RadarMark />
        <span className="login-aside__label">SENSING THE SPACE AROUND YOU</span>
      </div>
    </main>
  );
}
