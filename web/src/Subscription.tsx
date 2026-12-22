import { useEffect, useState, type ReactNode } from "react";
import { RefreshCw, ShieldCheck } from "lucide-react";
type Row = Record<string, any>;
const usd = (amount: number) =>
  amount.toLocaleString("en-US", { style: "currency", currency: "USD" });
function metrics(data: Row) {
  return (
    <div className="leaveCards">
      {Object.entries(data).map(([label, n]) => (
        <section key={label}>
          <p>{label}</p>
          <strong>{n}</strong>
        </section>
      ))}
    </div>
  );
}
export function Subscription({
  api,
  d,
}: {
  api: (path: string, body?: Row) => Promise<any>;
  d: Row;
}) {
  const [b, set] = useState<Row>(),
    [tab, select] = useState("Overview"),
    [busy, wait] = useState(false),
    [message, say] = useState("");
  async function load() {
    const state = await api("subscription");
    set(state);
    if (!state.admin) select("Support");
  }
  useEffect(() => {
    load().catch((e) => say(e.message));
  }, []);
  function form(
    path: string,
    label: string,
    defaults: Row = {},
    fields: ReactNode = null,
  ) {
    return (
      <form
        className="flowStack"
        onSubmit={async (e) => {
          e.preventDefault();
          if (busy) return;
          const f = e.currentTarget,
            body: Row = { ...defaults, ...Object.fromEntries(new FormData(f)) };
          if (path === "invoices" || path === "support")
            body.id = f.dataset.retry ||= crypto.randomUUID();
          if (path.endsWith("/payments"))
            body.eventId = f.dataset.retry ||= crypto.randomUUID();
          wait(true);
          say("");
          try {
            const result = await api("subscription/" + path, body);
            f.reset();
            delete f.dataset.retry;
            if (path === "invoices") select("Billing");
            await load();
            say(
              path.endsWith("/usage")
                ? result.employees +
                    " active employees · " +
                    result.documents +
                    " document versions"
                : "Saved",
            );
          } catch (e: any) {
            say(e.message);
          } finally {
            wait(false);
          }
        }}
      >
        {fields && <div className="timeFields">{fields}</div>}
        <button className="primary" disabled={busy}>
          {label}
        </button>
      </form>
    );
  }
  const plan = b?.plan;
  let content: ReactNode = null;
  if (b && tab === "Support")
    content = (
      <>
        <section className="clockCard">
          <div>
            <h2>
              <ShieldCheck size={18} />
              Temporary support access
            </h2>
            <p>
              Support grants reveal only active employee and document counts.
              Access is logged and expires automatically. Do not include
              employee information in messages.
            </p>
          </div>
        </section>
        {b.admin && (
          <section>
            <details>
              <summary>New support request</summary>
              {form(
                "support",
                "Grant access",
                {},
                <>
                  <label>
                    Support recipient
                    <select name="recipient" defaultValue="" required>
                      <option value="">Choose a colleague</option>
                      {d.employees
                        .filter((r: Row) => r.active && r.id !== d.me.id)
                        .map((e: Row) => (
                          <option key={e.id} value={e.id}>
                            {e.name} · #{e.id}
                          </option>
                        ))}
                    </select>
                  </label>
                  <label>
                    Subject
                    <input required name="subject" maxLength={120} />
                  </label>
                  <label>
                    Purpose
                    <input name="purpose" required maxLength={350} />
                  </label>
                  <label>
                    Minutes of access
                    <input
                      name="minutes"
                      type="number"
                      required
                      min="1"
                      max="60"
                      defaultValue="15"
                    />
                  </label>
                </>,
              )}
            </details>
          </section>
        )}
        {!b.tickets.length && (
          <section>
            <p>No support requests available.</p>
          </section>
        )}
        {b.tickets.map((r: Row) => {
          const base = "support/" + r.id + "/";
          return (
            <section key={r.id}>
              <div className="row">
                <h2>{r.subject}</h2>
                <b>
                  {r.resolution
                    ? "Resolved"
                    : r.revoked
                      ? "Revoked"
                      : r.available
                        ? "Open"
                        : "Expired"}
                </b>
              </div>
              <p>{r.purpose}</p>
              <p>
                {r.name} · Expires {new Date(r.expires).toLocaleString()} ·{" "}
                {r.reads} usage views
              </p>
              {r.resolution && <p>Resolution · {r.resolution}</p>}
              {r.available &&
                (r.author === d.me.id ? (
                  b.admin && form(base + "revoke", "Revoke access")
                ) : (
                  <>
                    {form(base + "usage", "View usage")}
                    <details>
                      <summary>Resolve request</summary>
                      {form(
                        base + "resolve",
                        "Resolve and end access",
                        {},
                        <label>
                          Resolution
                          <input name="note" required maxLength={350} />
                        </label>,
                      )}
                    </details>
                  </>
                ))}
            </section>
          );
        })}
      </>
    );
  else if (b?.admin && tab === "Overview")
    content = (
      <>
        <section className="clockCard">
          <div>
            <h2>
              {d.settings.display_name} · {plan?.tier || "No plan"}
            </h2>
            <p>
              Local billing simulation. No payment details are collected and no
              funds are transferred.
            </p>
          </div>
          <b>{b.status}</b>
        </section>
        {metrics({
          "Active seats": b.usage.employees,
          "Document versions": b.usage.documents,
          "Open invoices": b.invoices.filter((i: Row) => i.state === "Open")
            .length,
        })}
        {!plan ? (
          <section>
            <h2>Try Plus for 14 days</h2>
            <p>
              Activating this sandbox starts a single trial and enforces plan
              limits. Seven grace days follow. After grace, employee additions
              and new analytics pause until renewal. Existing HR records remain
              accessible.
            </p>
            <details>
              <summary>Review activation</summary>
              <p>
                This action cannot be reset from the dashboard. Existing access
                stays unchanged until activation.
              </p>
              {form("trial", "Start sandbox trial")}
            </details>
          </section>
        ) : (
          <section>
            <h2>Subscription access</h2>
            <p>
              Valid through {plan.validUntil} · Grace through {plan.graceUntil}
            </p>
            <p>
              New analytics and employee additions{" "}
              {b.status === "Expired" ? "paused" : "subject to plan limits"}.
              Daily report delivery is {b.daily ? "available" : "unavailable"}.
            </p>
            {form(
              "features",
              plan.dailyReports
                ? "Disable daily reports"
                : "Enable daily reports",
              { enabled: !plan.dailyReports, revision: plan.revision },
            )}
          </section>
        )}
        <div className="portalGrid">
          {b.tiers.map((t: Row) => (
            <section key={t.name}>
              <div className="row">
                <h2>{t.name}</h2>
                <b>{usd(t.price)} / seat</b>
              </div>
              <p>
                Up to {t.seats} employees · {t.files} document versions
              </p>
              <p>
                {t.name === "Plus"
                  ? "Includes daily reporting"
                  : "On-demand reporting"}
              </p>
              <b>
                {usd(t.price * b.usage.employees)} per 30 days at current usage
              </b>
              {b.usage.employees > t.seats || b.usage.documents > t.files ? (
                <p>Current usage exceeds this plan’s limits.</p>
              ) : (
                plan &&
                !b.invoices.some((i: Row) => i.state === "Open") &&
                form("invoices", "Create " + t.name + " invoice", {
                  tier: t.name,
                })
              )}
            </section>
          ))}
        </div>
      </>
    );
  else if (b?.admin)
    content = (
      <>
        <section>
          <h2>Invoices and payments</h2>
          <p>
            Sandbox only. Simulated payment changes your plan immediately and
            adds 30 days of coverage. Seat changes require a new invoice.
          </p>
        </section>
        {!b.invoices.length && (
          <section>
            <p>No invoices yet. Choose a plan under Overview.</p>
          </section>
        )}
        {b.invoices.map((i: Row) => (
          <section key={i.id + i.state}>
            <div className="row">
              <h2>
                {i.tier} · {usd(i.amount)}
              </h2>
              <b>{i.state}</b>
            </div>
            <p>
              {i.seats} seats × {usd(i.unit_price)} · Issued {i.issued}
            </p>
            <p>Invoice · {i.id}</p>
            {i.event_id && (
              <>
                <p>
                  Coverage added · {i.starts} – {i.ends}
                </p>
                <p>
                  Payment · {i.event_id} ·{" "}
                  {new Date(i.recorded).toLocaleString()}
                </p>
              </>
            )}
            {i.state === "Open" && (
              <div className="flowActions">
                {form("invoices/" + i.id + "/payments", "Simulate payment", {
                  currency: i.currency,
                  amount: i.amount,
                })}
                {form("invoices/" + i.id + "/void", "Void invoice")}
              </div>
            )}
          </section>
        ))}
      </>
    );
  return (
    <div className="timeOffice development subscription">
      <div className="row">
        <div className="tabs">
          {(b?.admin ? ["Overview", "Billing", "Support"] : ["Support"]).map(
            (name) => (
              <button
                key={name}
                aria-pressed={tab === name}
                disabled={busy}
                onClick={() => {
                  select(name);
                  say("");
                }}
              >
                {name}
              </button>
            ),
          )}
        </div>
        <div className="flowActions">
          <span role="status">{message || (!b ? "Loading…" : "")}</span>
          <button
            className="text"
            disabled={busy}
            onClick={() =>
              load()
                .then(() => say("Updated"))
                .catch((e) => {
                  set(undefined);
                  say(e.message);
                })
            }
          >
            <RefreshCw size={15} />
            Refresh
          </button>
        </div>
      </div>
      {content}
    </div>
  );
}
