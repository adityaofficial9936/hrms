import { useEffect, useState, type ReactNode } from "react";
import { CalendarDays, BookOpen, Plus, Settings2 } from "lucide-react";
type Row = Record<string, any>;
type Api = (path: string) => Promise<Row>;
type Open = (m: {
  title: string;
  path: string;
  body: ReactNode;
  submit: string;
  item?: Row;
}) => void;
function useAccount(api: Api, version: unknown) {
  const [account, set] = useState<Row>(),
    [error, fail] = useState("");
  useEffect(() => {
    let live = true;
    fail("");
    api("leaves")
      .then((v) => {
        if (live) set(v);
      })
      .catch((e) => {
        if (live) fail(e.message);
      });
    return () => {
      live = false;
    };
  }, [api, version]);
  return { account, error };
}
function types(items: Row[]) {
  return [...new Set(items.map((i) => i.kind))].map((k) => (
    <option key={k}>{k}</option>
  ));
}
export function LeaveFields({ api }: { api: Api }) {
  const { account, error } = useAccount(api, null);
  const [start, change] = useState(""),
    [hours, set] = useState("");
  return (
    <>
      <label>
        Leave type
        <select required name="kind" defaultValue="">
          <option value="" disabled>
            {error || (!account ? "Loading…" : "Select leave type")}
          </option>
          {account && types(account.rules)}
        </select>
      </label>
      <label>
        Duration
        <select
          name="hours"
          value={hours}
          onChange={(e) => set(e.target.value)}
        >
          <option value="">Full days</option>
          {[1, 2, 3, 4, 5, 6, 7].map((h) => (
            <option key={h} value={h}>
              {h === 4
                ? "Half day · 4 hours"
                : h === 1
                  ? "1 hour"
                  : h + " hours"}
            </option>
          ))}
        </select>
      </label>
      <label>
        Start date
        <input
          required
          type="date"
          name="starts"
          value={start}
          onChange={(e) => change(e.target.value)}
        />
      </label>
      {hours ? (
        <input type="hidden" name="ends" value={start} />
      ) : (
        <label>
          End date
          <input required min={start} type="date" name="ends" />
        </label>
      )}
      <label>
        Reason
        <textarea
          required
          maxLength={400}
          name="reason"
          rows={3}
          placeholder="Keep sensitive medical details private"
        />
      </label>
    </>
  );
}
function PolicyFields({ today }: { today: string }) {
  return (
    <>
      <label>
        Leave type
        <input
          name="kind"
          required
          maxLength={20}
          pattern="[A-Za-z][A-Za-z \-]{0,19}"
          placeholder="Existing or new type"
        />
      </label>
      <label>
        Effective date
        <input
          type="date"
          name="effective"
          min={today}
          defaultValue={today}
          required
        />
      </label>
      <div className="pair">
        <label>
          Days per year
          <input type="number" name="allowance" min={0} max={366} required />
        </label>
        <label>
          Carry limit in days
          <input
            type="number"
            name="carry"
            min={0}
            max={366}
            defaultValue="0"
            required
          />
        </label>
      </div>
      {[
        ["monthly", "Allocation", "Annual", "Monthly"],
        ["probationAllowed", "During probation", "Blocked", "Allowed"],
        [
          "sandwich",
          "Non-working days",
          "Exclude",
          "Count between working days",
        ],
        ["twoStep", "Review", "One reviewer", "Manager then HR or admin"],
      ].map(([name, label, no, yes]) => (
        <label key={name}>
          {label}
          <select
            name={name}
            defaultValue={name === "probationAllowed" ? "true" : "false"}
          >
            <option value="false">{no}</option>
            <option value="true">{yes}</option>
          </select>
        </label>
      ))}
      <small>
        Published versions are retained. Existing requests keep their original
        terms.
      </small>
    </>
  );
}
const days = (n: number) => Number((n / 480).toFixed(3));
export function LeavePanel({
  d,
  api,
  open,
  staff,
}: {
  d: Row;
  api: Api;
  open: Open;
  staff: boolean;
}) {
  const { account: a, error } = useAccount(api, d);
  const [tab, select] = useState("Balances"),
    [month, choose] = useState("");
  if (error) return <p role="alert">{error}</p>;
  if (!a) return <p role="status">Loading leave balances…</p>;
  const period = month || a.today.slice(0, 7);
  const approved = d.leaves
    .filter(
      (l: Row) =>
        l.status === "Approved" &&
        l.starts.slice(0, 7) <= period &&
        l.ends.slice(0, 7) >= period,
    )
    .sort((x: Row, y: Row) => x.starts.localeCompare(y.starts));
  return (
    <div className="leaveAccount">
      <div className="tabs">
        {["Balances", "Ledger", "Calendar", "Policies"].map((t, i) => {
          const Icon = [CalendarDays, BookOpen, CalendarDays, Settings2][i];
          return (
            <button key={t} aria-pressed={t === tab} onClick={() => select(t)}>
              <Icon size={15} />
              {t}
            </button>
          );
        })}
      </div>
      {tab === "Balances" && (
        <>
          <div className="leaveCards">
            {a.balances.map((b: Row) => (
              <section key={b.kind}>
                <h2>{b.kind}</h2>
                <p>
                  <strong>{days(b.available)}</strong> days left
                </p>
                <small>
                  {days(b.used)} approved · {days(b.reserved)} pending
                </small>
              </section>
            ))}
          </div>
          <div className="flowActions">
            <span>My {a.today.slice(0, 4)} balance · 8 hours per day</span>
            {staff && (
              <button
                className="text"
                onClick={() =>
                  open({
                    title: "Allocate leave",
                    path: "leaves/credits",
                    submit: "Add credit",
                    item: { id: crypto.randomUUID() },
                    body: (
                      <>
                        <label>
                          Employee
                          <select required name="employee" defaultValue="">
                            <option value="" disabled>
                              Choose employee
                            </option>
                            {d.employees
                              .filter((e: Row) => e.active && e.id !== d.me.id)
                              .map((e: Row) => (
                                <option key={e.id} value={e.id}>
                                  {e.name} · {e.employee_code || e.id}
                                </option>
                              ))}
                          </select>
                        </label>
                        <label>
                          Leave type
                          <select name="kind">{types(a.balances)}</select>
                        </label>
                        <label>
                          Extra days this year
                          <input
                            required
                            name="days"
                            type="number"
                            min={1}
                            max={366}
                          />
                        </label>
                      </>
                    ),
                  })
                }
              >
                <Plus size={16} />
                Allocate leave
              </button>
            )}
          </div>
        </>
      )}
      {tab === "Ledger" && (
        <section>
          <h2>My balance ledger · {a.today.slice(0, 4)}</h2>
          <div className="scroll">
            <table>
              <thead>
                <tr>
                  {[
                    "Type",
                    "Accrued",
                    "Carried",
                    "Credits",
                    "Reserved",
                    "Used",
                    "Available",
                  ].map((k) => (
                    <th key={k}>{k}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {a.balances.map((b: Row) => (
                  <tr key={b.kind}>
                    <td>{b.kind}</td>
                    {[
                      "accrued",
                      "carried",
                      "credits",
                      "reserved",
                      "used",
                      "available",
                    ].map((k) => (
                      <td key={k}>{days(b[k])}</td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <h3>Account activity</h3>
          {!a.ledger.length && !a.legacy.length && <p>No movements yet.</p>}
          {a.ledger.map((l: Row, i: number) => (
            <div className="row line" key={i}>
              <span>
                {l.kind} · {l.movement}
                {l.request_id ? " #" + l.request_id : ""}
                <small>
                  {new Date(l.created).toLocaleDateString()} · Leave year{" "}
                  {l.leave_year}
                </small>
              </span>
              <b>{days(l.delta_minutes)} days</b>
            </div>
          ))}
          {a.legacy.map((l: Row) => (
            <div className="row line" key={l.id}>
              <span>
                {l.kind} · Opening reserve #{l.id} · {l.starts}
              </span>
              <b>−{l.days} days</b>
            </div>
          ))}
        </section>
      )}
      {tab === "Calendar" && (
        <section>
          <div className="flowActions">
            <h2>Approved leave</h2>
            <input
              aria-label="Leave month"
              type="month"
              value={period}
              onChange={(e) => choose(e.target.value)}
            />
          </div>
          {approved.length === 0 && <p>No approved leave this month.</p>}
          {approved.map((l: Row) => (
            <div key={l.id} className="row line">
              <b>{l.name}</b>
              <span>
                {l.starts} – {l.ends} · {Number(l.days)} days
              </span>
            </div>
          ))}
        </section>
      )}
      {tab === "Policies" && (
        <section>
          <div className="flowActions">
            <h2>Policy versions</h2>
            {staff && (
              <button
                className="text"
                onClick={() =>
                  open({
                    title: "Publish policy",
                    path: "leaves/policies",
                    body: <PolicyFields today={a.today} />,
                    submit: "Publish policy",
                  })
                }
              >
                <Plus size={16} />
                New policy
              </button>
            )}
          </div>
          <div className="scroll">
            <table>
              <thead>
                <tr>
                  {[
                    "Type",
                    "Effective",
                    "Days",
                    "Accrual",
                    "Carry limit",
                    "Probation",
                    "Days off",
                    "Review",
                  ].map((k) => (
                    <th key={k}>{k}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {[...a.rules].reverse().map((p: Row) => (
                  <tr key={p.id || p.kind}>
                    <td>{p.kind}</td>
                    <td>{p.id ? p.effective : "Default"}</td>
                    <td>{p.allowance}</td>
                    <td>{p.monthly ? "Monthly" : "Annual"}</td>
                    <td>{p.carry}</td>
                    <td>{p.probationAllowed ? "Allowed" : "Blocked"}</td>
                    <td>{p.sandwich ? "Count between" : "Exclude"}</td>
                    <td>{p.twoStep ? "Manager → HR" : "Single"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}
      <h2>Request history</h2>
    </div>
  );
}
