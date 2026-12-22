import { useEffect, useState } from "react";
import { KeyRound, RefreshCw, ShieldCheck } from "lucide-react";
type Row = Record<string, any>;
export function Integrations({
  api,
}: {
  api: (path: string, body?: Row) => Promise<any>;
}) {
  const [data, set] = useState<Row>(),
    [tab, view] = useState("Connection"),
    [secret, reveal] = useState<Row>(),
    [message, say] = useState(""),
    [busy, wait] = useState(false);
  async function load() {
    set(await api("integrations"));
  }
  useEffect(() => {
    load().catch((e) => say(e.message));
  }, []);
  useEffect(() => {
    if (!secret) return;
    const timeout = setTimeout(() => reveal(undefined), 60000);
    const hide = () => {
      if (document.hidden) reveal(undefined);
    };
    document.addEventListener("visibilitychange", hide);
    return () => {
      clearTimeout(timeout);
      document.removeEventListener("visibilitychange", hide);
    };
  }, [secret]);
  async function send(path: string, body: Row = {}, f?: HTMLFormElement) {
    if (busy) return;
    wait(true);
    say("");
    reveal(undefined);
    try {
      const result = await api("integrations/" + path, body);
      if (path === "keys") reveal(result);
      if (f) {
        delete f.dataset.retry;
        f.reset();
      }
      try {
        await load();
        say("Saved");
      } catch {
        say("Saved. Refresh to see the latest status.");
      }
    } catch (e: any) {
      say(e.message);
    } finally {
      wait(false);
    }
  }
  const stamp = (s: string) => new Date(s).toLocaleString();
  const probes: Row[] = data?.probes || [];
  return (
    <div className="timeOffice development integration">
      <div className="row">
        <div className="tabs">
          {["Connection", "Status keys", "Delivery history"].map((t) => (
            <button
              disabled={busy}
              key={t}
              aria-pressed={t === tab}
              onClick={() => {
                view(t);
                say("");
                reveal(undefined);
              }}
            >
              {t}
            </button>
          ))}
        </div>
        <div className="flowActions">
          <span role="status">
            {busy ? "Working…" : message || (!data ? "Loading…" : "")}
          </span>
          <button
            className="text"
            disabled={busy}
            onClick={() =>
              load()
                .then(() => say("Updated"))
                .catch((e) => {
                  set(undefined);
                  reveal(undefined);
                  say(e.message);
                })
            }
          >
            <RefreshCw size={15} />
            Refresh
          </button>
        </div>
      </div>
      {data &&
        (tab === "Connection" ? (
          <>
            <section className="clockCard">
              <div>
                <h2>
                  <ShieldCheck size={20} />
                  Signed webhooks
                </h2>
                <p>
                  Local connection checks only. Each test sends an event
                  identifier and type. No employee records are included.
                </p>
              </div>
              <b>{data.configured ? "Configured" : "Disabled"}</b>
            </section>
            <section>
              <h2>Receiver</h2>
              <p>Company · {data.company}</p>
              <p>Last check · {probes[0]?.state || "None"}</p>
              {data.configured ? (
                <form
                  className="flowStack"
                  onSubmit={(e) => {
                    e.preventDefault();
                    const f = e.currentTarget;
                    send(
                      "probes",
                      { id: (f.dataset.retry ||= crypto.randomUUID()) },
                      f,
                    );
                  }}
                >
                  <button className="primary" disabled={busy}>
                    Queue test event
                  </button>
                </form>
              ) : (
                <p>
                  The operator must configure a loopback port and signing secret
                  before sending test events.
                </p>
              )}
            </section>
            <section>
              <h2>Data access</h2>
              <p>
                Status keys only check receiver configuration and the last
                delivery state. Use a separate key per monitor.
              </p>
              <p>
                External AI processing is off. Recruitment drafts use local
                templates.
              </p>
            </section>
          </>
        ) : tab === "Status keys" ? (
          <>
            <section>
              <h2>Issue a status key</h2>
              <p>
                Only the status endpoint accepts these keys. The secret is shown
                once. Store it in a secure credential manager.
              </p>
              <form
                className="flowStack"
                onSubmit={(e) => {
                  e.preventDefault();
                  const f = e.currentTarget;
                  send("keys", Object.fromEntries(new FormData(f)), f);
                }}
              >
                <div className="timeFields">
                  <label>
                    Key label
                    <input
                      name="label"
                      maxLength={80}
                      required
                      autoComplete="off"
                    />
                  </label>
                  <label>
                    Valid days
                    <input
                      name="days"
                      required
                      type="number"
                      min={1}
                      max={90}
                      defaultValue={30}
                    />
                  </label>
                </div>
                <button className="primary" disabled={busy || !!secret}>
                  <KeyRound size={15} />
                  Issue key
                </button>
              </form>
              {secret && (
                <div className="payEntry">
                  <label>
                    One-time secret
                    <input
                      type="password"
                      readOnly
                      autoComplete="off"
                      value={secret.secret}
                      onFocus={(e) => e.target.select()}
                    />
                  </label>
                  <p>
                    Copy the selected value now. It clears after one minute or
                    when this tab is hidden.
                  </p>
                  <div className="flowActions">
                    <button
                      className="text"
                      onClick={() =>
                        navigator.clipboard
                          .writeText(secret.secret)
                          .then(() => say("Copied"))
                          .catch(() =>
                            say("Select the field and copy manually."),
                          )
                      }
                    >
                      Copy key
                    </button>
                    <button onClick={() => reveal(undefined)}>
                      Dismiss key
                    </button>
                  </div>
                </div>
              )}
            </section>
            <section>
              <h2>Access history</h2>
              <p>
                GET /api/v1/integrations/status · Set X-Company to{" "}
                {data.company} and X-Status-Key to the secret.
              </p>
              {!data.keys.length && <p>No keys issued.</p>}
              {data.keys.map((r: Row) => (
                <div className="payEntry" key={r.id}>
                  <div className="row">
                    <b>{r.label}</b>
                    <span>
                      {r.revoked
                        ? "Revoked"
                        : Date.parse(r.expires) <= Date.now()
                          ? "Expired"
                          : "Active"}
                    </span>
                  </div>
                  <p>
                    Issued {stamp(r.created)} · Expires {stamp(r.expires)}
                  </p>
                  {!r.revoked && Date.parse(r.expires) > Date.now() && (
                    <details>
                      <summary>Revoke key</summary>
                      <p>The monitor will lose access immediately.</p>
                      <button
                        disabled={busy}
                        className="primary"
                        onClick={() => send("keys/" + r.id + "/revoke")}
                      >
                        Confirm revocation
                      </button>
                    </details>
                  )}
                </div>
              ))}
            </section>
          </>
        ) : (
          <>
            <section>
              <h2>Delivery history</h2>
              <p>
                Last 100 checks. Connection failures retry up to twice. Verify
                uncertain outcomes with the receiver before recording a
                decision.
              </p>
            </section>
            {!probes.length && (
              <section>
                <p>No test events yet.</p>
              </section>
            )}
            {probes.map((r) => {
              const path = "probes/" + r.id + "/review";
              return (
                <section key={r.id}>
                  <div className="row">
                    <h2>Connection test</h2>
                    <b>{r.state}</b>
                  </div>
                  <p>{r.id}</p>
                  <p>
                    Queued {stamp(r.created)} · Attempts {r.attempts}
                  </p>
                  {r.received && <p>Receipt · {stamp(r.received)}</p>}
                  {r.state === "Retry" && <p>Retry after {stamp(r.next_at)}</p>}
                  {["Queued", "Retry"].includes(r.state) && (
                    <button
                      disabled={busy}
                      onClick={() => send(path, { outcome: "Cancelled" })}
                    >
                      Cancel delivery
                    </button>
                  )}
                  {r.state === "Reconcile" && (
                    <details>
                      <summary>Record verified outcome</summary>
                      <p>
                        Only confirm an outcome after checking the receiver’s
                        records. This action does not resend the event.
                      </p>
                      <div className="flowActions">
                        {["Confirmed", "NotReceived"].map((v) => (
                          <button
                            key={v}
                            disabled={busy}
                            onClick={() => send(path, { outcome: v })}
                          >
                            {v === "Confirmed" ? "Received" : "Not received"}
                          </button>
                        ))}
                      </div>
                    </details>
                  )}
                </section>
              );
            })}
          </>
        ))}
    </div>
  );
}
export function Drafts() {
  const [draft, set] = useState("");
  return (
    <div className="timeOffice development">
      <section>
        <h2>Recruitment drafts</h2>
        <p>
          Use local templates for a first draft. Review wording and job
          requirements before use. Nothing is sent or published.
        </p>
        <form
          className="flowStack"
          onSubmit={(e) => {
            e.preventDefault();
            const f = new FormData(e.currentTarget),
              title = String(f.get("title")).trim(),
              work = String(f.get("work")).trim(),
              skill = String(f.get("skill")).trim();
            set(
              f.get("kind") === "Job description"
                ? [
                    title,
                    "What you’ll do",
                    work,
                    "What we’re looking for",
                    "Experience applying " +
                      skill +
                      " to work relevant to this role. Include an example of your approach and the outcome.",
                  ].join("\n\n")
                : [
                    "Interview guide · " + title,
                    "1. Tell us about a time you applied " +
                      skill +
                      ". What changed as a result?",
                    "2. Consider this responsibility: " +
                      work +
                      "\nHow would you approach it and decide what to prioritize?",
                    "3. How would you measure the outcome and communicate trade-offs to colleagues?",
                    "Use the same job-related criteria for each candidate. Record evidence for human review.",
                  ].join("\n\n"),
            );
          }}
        >
          <div className="timeFields">
            <label>
              Template
              <select name="kind">
                <option>Job description</option>
                <option>Interview guide</option>
              </select>
            </label>
            <label>
              Role
              <input name="title" required maxLength={100} />
            </label>
            <label>
              Core skill
              <input name="skill" required maxLength={100} />
            </label>
          </div>
          <label>
            Main responsibility
            <textarea name="work" rows={3} maxLength={500} required />
          </label>
          <button className="primary">Create draft</button>
        </form>
      </section>
      {draft && (
        <section>
          <h2>Review draft</h2>
          <div className="flowStack">
            <label>
              Editable text
              <textarea
                rows={12}
                value={draft}
                onChange={(e) => set(e.target.value)}
              />
            </label>
            <button className="text" onClick={() => set("")}>
              Discard draft
            </button>
          </div>
        </section>
      )}
    </div>
  );
}
