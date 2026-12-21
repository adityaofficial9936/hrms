import { useState, type FormEvent, type ReactNode } from "react";

type Operation = "login" | "activate" | "reset";
type Props = {
  brand: ReactNode;
  send: (path: string, body: Record<string, string>) => Promise<any>;
  signedIn: (token: string) => Promise<void>;
};

export function CompanyLogin({ brand, send, signedIn }: Props) {
  const [purpose, choose] = useState<Operation>("login");
  const [challenge, next] = useState("");
  const [error, fail] = useState("");
  const [busy, working] = useState(false);
  const [email, change] = useState("");
  function reset(p: Operation) {
    choose(p);
    next("");
    fail("");
  }
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (busy) return;
    working(true);
    fail("");
    const fields = Object.fromEntries(new FormData(e.currentTarget)) as Record<
      string,
      string
    >;
    try {
      if (!challenge) {
        const result = await send("auth/login", { ...fields, purpose });
        next(result.challenge);
      } else {
        const result = await send("auth/verify", { ...fields, challenge });
        await signedIn(result.accessToken);
      }
    } catch (err) {
      fail(err instanceof Error ? err.message : "Please try again.");
    } finally {
      working(false);
    }
  }
  return (
    <div className="center">
      <form className="modal" onSubmit={submit}>
        {brand}
        <h1>
          {challenge
            ? "Check your email"
            : purpose === "activate"
              ? "Activate your account"
              : purpose === "reset"
                ? "Reset password"
                : "Welcome back"}
        </h1>
        {challenge ? (
          <>
            <p>
              If the details match an eligible account, an eight-digit code will
              arrive at {email}. It expires in five minutes.
            </p>
            <label>
              Verification code
              <input
                autoFocus
                required
                name="code"
                autoComplete="one-time-code"
                pattern="[0-9]{8}"
                inputMode="numeric"
                maxLength={8}
              />
            </label>
            {purpose !== "activate" && (
              <label>
                Authenticator code, if enabled
                <input
                  name="otp"
                  inputMode="numeric"
                  pattern="[0-9]{6}"
                  maxLength={6}
                />
              </label>
            )}
            {purpose !== "login" && (
              <label>
                New password · 14 characters minimum
                <input
                  required
                  type="password"
                  name="password"
                  minLength={14}
                  maxLength={72}
                  autoComplete="new-password"
                />
              </label>
            )}
          </>
        ) : (
          <>
            <label>
              Work email
              <input
                autoFocus
                required
                name="username"
                type="email"
                autoComplete="username"
                value={email}
                onChange={(e) => change(e.target.value)}
              />
            </label>
            {purpose === "login" && (
              <label>
                Password
                <input
                  required
                  type="password"
                  name="password"
                  autoComplete="current-password"
                />
              </label>
            )}
          </>
        )}
        {error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}
        <button className="primary" disabled={busy}>
          {busy
            ? "Please wait…"
            : challenge
              ? "Verify and sign in"
              : "Send verification code"}
        </button>
        {challenge || purpose !== "login" ? (
          <button type="button" onClick={() => reset("login")}>
            Back to sign in
          </button>
        ) : (
          <div className="row">
            <button
              className="text"
              type="button"
              onClick={() => reset("activate")}
            >
              Activate account
            </button>
            <button
              type="button"
              className="text"
              onClick={() => reset("reset")}
            >
              Forgot password?
            </button>
          </div>
        )}
      </form>
    </div>
  );
}
