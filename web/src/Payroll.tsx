import { useEffect, useState, type FormEvent } from "react";
import {
  LockKeyhole,
  ShieldCheck,
  History,
  Calculator,
  Plus,
  Wallet,
} from "lucide-react";
import { formatMoney } from "./Preferences";
type Row = Record<string, any>;
const components: Row = {
  basic: "Basic pay",
  housing: "Housing allowance",
  allowances: "Other fixed allowances",
  employeeContribution: "Employee contribution",
  employerContribution: "Employer contribution",
  overtimeRate: "Overtime rate per hour",
};
const changeTypes = [
  "Bonus",
  "Incentive",
  "Arrears",
  "Reimbursement",
  "Loan",
  "Advance",
  "Deduction",
  "UnpaidHours",
];
const money = (v: number, c: string) => formatMoney(v, c, "en-IN");
function Summary({ preview: p }: { preview: Row }) {
  const amount = (v: number) => money(v, p.currency);
  return (
    <>
      <div className="leaveCards">
        {[
          ["Gross", p.gross],
          ["Deductions", p.deductions],
          ["Reimbursements", p.reimbursements],
          ["Net", p.net],
        ].map(([k, v]) => (
          <section key={k}>
            <small>{k}</small>
            <h2>{amount(v)}</h2>
          </section>
        ))}
      </div>
      <section>
        <div className="row">
          <h2>
            {p.period} · {p.lines.length} employees
          </h2>
          <span>Cost including employer contributions · {amount(p.cost)}</span>
        </div>
        <div className="scroll">
          <table>
            <thead>
              <tr>
                {[
                  "Employee",
                  "Days",
                  "Fixed",
                  "Unpaid loss",
                  "OT",
                  "Variable",
                  "Gross",
                  "Deductions",
                  "Reimbursed",
                  "Net",
                ].map((k) => (
                  <th key={k}>{k}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {p.lines.map((line: Row) => (
                <tr key={line.employee}>
                  <td>
                    {line.name}
                    <small>
                      #{line.employee} · revision {line.revision}
                    </small>
                  </td>
                  <td>{line.eligible}</td>
                  {[
                    "fixed",
                    "loss",
                    "overtime",
                    "variable",
                    "gross",
                    "deductions",
                    "reimbursement",
                    "net",
                  ].map((k) => (
                    <td key={k}>{amount(line.totals[k])}</td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <details>
          <summary>Calculation details</summary>
          {p.lines.map((line: Row) => (
            <div className="payEntry" key={line.employee}>
              <b>
                {line.name} · #{line.employee}
              </b>
              <p>
                Joined {line.joined} · {line.overtimeMinutes} overtime minutes ·
                Employer cost {amount(line.totals.cost)}
              </p>
              <p>
                {Object.keys(components)
                  .map((k) => components[k] + " " + amount(line.terms[k]))
                  .join(" · ")}
              </p>
              {line.changes.map((v: Row) => (
                <p key={v.id}>
                  {v.reverses ? "Reversal · " : ""}
                  {v.category} ·{" "}
                  {v.category === "UnpaidHours"
                    ? v.amount + " hours"
                    : amount(v.amount)}
                </p>
              ))}
            </div>
          ))}
        </details>
      </section>
    </>
  );
}
export function Payroll({
  api,
  d,
}: {
  api: (path: string, body?: Row) => Promise<any>;
  d: Row;
}) {
  const [data, set] = useState<Row>(),
    [tab, select] = useState("Monthly preview"),
    [period, month] = useState(d.today.slice(0, 7) as string),
    [quote, show] = useState<Row>(),
    [busy, wait] = useState(false),
    [message, notify] = useState(""),
    [category, choose] = useState("Bonus");
  async function load() {
    set(await api("payroll/office"));
  }
  useEffect(() => {
    load().catch((e) => notify(e.message));
  }, []);
  async function post(path: string, body?: Row, form?: HTMLFormElement) {
    wait(true);
    notify("");
    try {
      const result = await api("payroll/" + path, body);
      if (path.endsWith("/coverage"))
        notify(
          "Reviewed evidence covers " + period + ". Live use remains disabled.",
        );
      else if (path === "preview") show({ ...result, id: crypto.randomUUID() });
      else if (path.startsWith("snapshots")) {
        show({ preview: result });
        select("Monthly preview");
        month(result.period);
        await load();
      } else {
        show(undefined);
        form?.reset();
        choose("Bonus");
        notify("Saved");
        await load();
      }
    } catch (e: any) {
      notify(e.message);
    } finally {
      wait(false);
    }
  }
  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = e.currentTarget,
      b: Row = Object.fromEntries(new FormData(form));
    if (tab === "Salary structures") {
      const { employee, effective, ...components } = b;
      post("structures", { employee, effective, components }, form);
    } else if (tab === "Adjustments") {
      post(
        "adjustments",
        { ...b, period, id: (form.dataset.key ||= crypto.randomUUID()) },
        form,
      );
    } else {
      const { basis, expected, ...rule } = b;
      post("rules", { ...rule, examples: [{ basis, expected }] }, form);
    }
  }
  if (!data) return <p role="status">{message || "Loading payroll…"}</p>;
  const me = d.me,
    employee = (
      <label>
        Employee
        <select name="employee" defaultValue="" required>
          <option value="" disabled>
            Select employee
          </option>
          {d.employees
            .filter((e: Row) => e.active)
            .map((e: Row) => (
              <option key={e.id} value={e.id}>
                {e.name} · #{e.id}
              </option>
            ))}
        </select>
      </label>
    );
  const locked = data.history.find(
    (h: Row) => h.period_start.slice(0, 7) === period,
  );
  function review(r: Row, rule: boolean) {
    const checks = data!.checks.filter(
      (c: Row) => (rule ? c.rule_id : c.terms_id) === r.id,
    );
    const rejected = checks.some((c: Row) => !c.accepted);
    const can =
      !rejected &&
      checks.length < 2 &&
      r.author !== me.id &&
      r.employee !== me.id &&
      !checks.some((c: Row) => c.reviewer === me.id) &&
      (!checks.length || me.access_role === "ADMIN");
    return (
      <div className="flowActions">
        <span>
          {rejected
            ? "Rejected"
            : checks.length === 2
              ? "Input checks recorded"
              : checks.length
                ? "Awaiting admin check"
                : "Awaiting independent check"}
        </span>
        {can &&
          [true, false].map((accepted) => (
            <button
              type="button"
              disabled={busy}
              key={String(accepted)}
              className="text"
              onClick={() => post("checks", { id: r.id, rule, accepted })}
            >
              {accepted ? "Record check" : "Reject"}
            </button>
          ))}
        {checks.map((c: Row) => (
          <small key={c.stage}>
            {c.stage} · #{c.reviewer} ·{" "}
            {new Date(c.created).toLocaleDateString()}
          </small>
        ))}
      </div>
    );
  }
  return (
    <div className="timeOffice payOffice">
      <div className="tabs">
        {[
          "Monthly preview",
          "Salary structures",
          "Adjustments",
          "Rule evidence",
          "History",
        ].map((t, i) => {
          const Icon = [Calculator, Wallet, Plus, ShieldCheck, History][i];
          return (
            <button
              key={t}
              disabled={busy}
              aria-pressed={tab === t}
              onClick={() => {
                select(t);
                notify("");
                choose("Bonus");
              }}
            >
              <Icon size={16} />
              {t}
            </button>
          );
        })}
      </div>
      <div className="flowActions">
        <LockKeyhole size={16} />
        <span>Simulation only · Live payroll, tax and payments disabled</span>
      </div>
      {message && <div role="status">{message}</div>}
      {(tab === "Monthly preview" ||
        tab === "Adjustments" ||
        tab === "Rule evidence") && (
        <div className="flowActions">
          <label>
            Pay month{" "}
            <input
              type="month"
              disabled={busy}
              value={period}
              onChange={(e) => {
                month(e.target.value);
                show(undefined);
                notify("");
              }}
            />
          </label>
          {tab === "Monthly preview" && (
            <button
              className="primary"
              disabled={!period || busy}
              onClick={() =>
                locked
                  ? post("snapshots/" + locked.id)
                  : post("preview", { period })
              }
            >
              {locked ? "Open locked preview" : "Calculate preview"}
            </button>
          )}
        </div>
      )}
      {tab === "Monthly preview" &&
        (!quote ? (
          <section>
            <h2>
              {locked ? "Monthly preview locked" : "Prepare a monthly preview"}
            </h2>
            <p>
              Only active employees with an effective salary structure are
              included. Proration uses calendar days from joining. Overtime
              comes from completed attendance. Enter unpaid hours under
              Adjustments.
            </p>
            <p>Preview currency · {data.currency}</p>
          </section>
        ) : (
          <>
            <Summary preview={quote.preview} />
            {quote.token && (
              <form
                className="flowActions"
                onSubmit={(e) => {
                  e.preventDefault();
                  post("snapshots", {
                    period,
                    id: quote.id,
                    token: quote.token,
                  });
                }}
              >
                <label>
                  <input type="checkbox" required /> Freeze this simulation
                  permanently. Later corrections need another month.
                </label>
                <button disabled={busy} className="primary">
                  Lock preview
                </button>
              </form>
            )}
          </>
        ))}
      {tab === "Salary structures" && (
        <section>
          <h2>Monthly salary inputs · {data.currency}</h2>
          <form className="flowStack" onSubmit={submit}>
            <div className="timeFields">
              {employee}
              <label>
                Effective month
                <input
                  name="effective"
                  type="month"
                  defaultValue={period}
                  required
                />
              </label>
              {Object.keys(components).map((k) => (
                <label key={k}>
                  {components[k]}
                  <input
                    required
                    name={k}
                    type="number"
                    min={k === "basic" ? "0.01" : "0"}
                    step="0.01"
                    defaultValue={k === "basic" ? "" : "0"}
                  />
                </label>
              ))}
            </div>
            <button className="primary" disabled={busy}>
              Save structure
            </button>
          </form>
          {data.terms.map((r: Row) => {
            const t = JSON.parse(r.components);
            return (
              <div key={r.id} className="payEntry">
                <b>
                  {r.name} · #{r.employee} · {r.effective.slice(0, 7)} ·
                  Revision {r.revision}
                </b>
                <p>
                  {Object.keys(components)
                    .map((k) => components[k] + " " + money(t[k], r.currency))
                    .join(" · ")}
                </p>
                {review(r, false)}
              </div>
            );
          })}
        </section>
      )}
      {tab === "Adjustments" && (
        <section>
          <h2>Monthly adjustments</h2>
          {!locked && (
            <form
              className="flowStack"
              onSubmit={submit}
              key={data.changes.length}
            >
              <div className="timeFields">
                {employee}
                <label>
                  Category
                  <select
                    name="category"
                    value={category}
                    onChange={(e) => choose(e.target.value)}
                  >
                    {changeTypes.map((t) => (
                      <option key={t} value={t}>
                        {t === "UnpaidHours" ? "Unpaid hours" : t}
                      </option>
                    ))}
                  </select>
                </label>
                <label>
                  {category === "UnpaidHours"
                    ? "Hours"
                    : "Amount · " + data.currency}
                  <input
                    name="amount"
                    type="number"
                    min="0.01"
                    step="0.01"
                    required
                  />
                </label>
              </div>
              <button className="primary" disabled={busy || !period}>
                Add adjustment
              </button>
            </form>
          )}
          <p>
            Loan and advance entries reduce net pay. Choose an open month above
            to post a reversal.
          </p>
          {data.changes.map((c: Row) => (
            <div className="row payEntry" key={c.id}>
              <span>
                {c.name} · {c.period_start.slice(0, 7)} · {c.category} ·{" "}
                {c.category === "UnpaidHours"
                  ? c.amount + " hours"
                  : money(c.amount, c.currency)}
              </span>
              {c.reverses ? (
                "Reversal"
              ) : data.changes.some((v: Row) => v.reverses === c.id) ? (
                "Reversed"
              ) : (
                <button
                  disabled={
                    busy || !!locked || period < c.period_start.slice(0, 7)
                  }
                  className="text"
                  onClick={() =>
                    post("adjustments/" + c.id + "/reverse", { period })
                  }
                >
                  Reverse in {period}
                </button>
              )}
            </div>
          ))}
        </section>
      )}
      {tab === "Rule evidence" && (
        <section>
          <h2>Unverified rule register</h2>
          <p>
            Only a percentage of a supplied basis can be tested. Two input
            checks do not authorize live use. Use document references without
            personal details.
          </p>
          <details>
            <summary>Propose rule</summary>
            <form className="flowStack" onSubmit={submit}>
              <div className="timeFields">
                {Object.entries({
                  jurisdiction: "Jurisdiction",
                  applicability: "Employer scope",
                  code: "Rule code",
                  version: "Version",
                  source: "Source reference",
                  exampleReference: "Signed example reference",
                }).map(([k, label]) => (
                  <label key={k}>
                    {label}
                    <input
                      name={k}
                      required
                      pattern={
                        k === "code" ? "[A-Z][A-Z0-9_]{0,29}" : undefined
                      }
                    />
                  </label>
                ))}
                <label>
                  Valid from
                  <input type="date" name="starts" required />
                </label>
                <label>
                  Valid through
                  <input type="date" name="ends" required />
                </label>
                <label>
                  Percentage
                  <input
                    type="number"
                    name="percent"
                    min="0"
                    max="100"
                    step="0.000001"
                    required
                  />
                </label>
                <label>
                  Round result to cents
                  <select name="rounding">
                    <option>HALF_UP</option>
                    <option>HALF_EVEN</option>
                    <option>DOWN</option>
                  </select>
                </label>
                <label>
                  Example basis
                  <input
                    required
                    name="basis"
                    type="number"
                    min="0"
                    step="0.01"
                  />
                </label>
                <label>
                  Expected result
                  <input
                    required
                    name="expected"
                    type="number"
                    min="0"
                    step="0.01"
                  />
                </label>
              </div>
              <button className="primary" disabled={busy}>
                Replay and save
              </button>
            </form>
          </details>
          {data.rules.map((r: Row) => {
            const v = JSON.parse(r.evidence);
            return (
              <div key={r.id} className="payEntry">
                <b>
                  {v.code} · {v.version} · {v.jurisdiction} · {v.applicability}
                </b>
                <p>
                  {v.starts} – {v.ends} · {v.percent}% · {v.rounding}
                </p>
                <p>
                  {v.source} · {v.exampleReference}
                </p>
                {v.examples.map((ex: Row, i: number) => (
                  <p key={i}>
                    {ex.basis} → {ex.expected}
                  </p>
                ))}
                {review(r, true)}
                <button
                  disabled={busy || !period}
                  className="text"
                  onClick={() =>
                    post("rules/" + r.id + "/coverage", { period })
                  }
                >
                  Check evidence coverage · {period}
                </button>
              </div>
            );
          })}
        </section>
      )}
      {tab === "History" && (
        <section>
          <h2>Locked simulations</h2>
          {!data.history.length && <p>No previews locked yet.</p>}
          {data.history.map((h: Row) => (
            <div key={h.id} className="row payEntry">
              <span>
                {h.period_start.slice(0, 7)} · {h.currency} · Prepared by #
                {h.author} · {new Date(h.created).toLocaleDateString()}
              </span>
              <button
                className="text"
                disabled={busy}
                onClick={() => post("snapshots/" + h.id)}
              >
                View snapshot
              </button>
            </div>
          ))}
        </section>
      )}
      <h2>Individual simulated payslips · INR</h2>
    </div>
  );
}
