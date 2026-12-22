import { useState, useEffect, type ReactNode } from "react";
import { RefreshCw } from "lucide-react";
type Row = Record<string, any>;
type Props = {
  base: string;
  d: Row;
  api: (path: string, body?: Row) => Promise<any>;
};
const tabs: Record<string, string[]> = {
  assets: ["Inventory", "Register"],
  expenses: ["Claims", "New claim", "Summary", "Categories"],
  projects: ["Timesheet", "Log time", "Reports", "Projects"],
};
const money = (n: number) =>
  n.toLocaleString(undefined, {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
const hours = (n: number) => Math.floor(n / 60) + "h " + (n % 60) + "m";
function monday(date: string) {
  const day = new Date(date + "T12:00:00Z");
  day.setUTCDate(day.getUTCDate() - ((day.getUTCDay() + 6) % 7));
  return day.toISOString().slice(0, 10);
}
function field(title: string, name: string, props: Row = {}) {
  return (
    <label>
      {title}
      <input name={name} required {...props} />
    </label>
  );
}
function decimal(title: string, name: string, props: Row = {}) {
  return field(title, name, {
    type: "number",
    step: "0.01",
    min: "0.01",
    ...props,
  });
}
function pick(title: string, name: string, rows: Row[], optional = false) {
  return (
    <label>
      {title}
      <select name={name} required={!optional} defaultValue="">
        <option value="">{optional ? "None" : "Choose…"}</option>
        {rows.map((r) => (
          <option key={r.id} value={r.id}>
            {r.name}
          </option>
        ))}
      </select>
    </label>
  );
}
function metrics(data: Row) {
  return (
    <div className="leaveCards">
      {Object.entries(data).map(([label, value]) => (
        <section key={label}>
          <p>{label}</p>
          <strong>{value}</strong>
        </section>
      ))}
    </div>
  );
}
function AssetFields({
  actions,
  people,
}: {
  actions: string[];
  people: Row[];
}) {
  const [action, set] = useState(actions[0]);
  return (
    <>
      <label>
        Action
        <select
          name="action"
          value={action}
          onChange={(e) => set(e.target.value)}
        >
          {actions.map((a) => (
            <option key={a}>{a}</option>
          ))}
        </select>
      </label>
      {["Assign", "Transfer"].includes(action) &&
        pick("Custodian", "employee", people)}
      {action !== "Acknowledge" &&
        field("Condition or incident", "condition", { maxLength: 250 })}
    </>
  );
}
export function Operations({ base, d, api }: Props) {
  const [b, set] = useState<Row>(),
    [busy, wait] = useState(false),
    [message, notify] = useState(""),
    [tab, select] = useState(tabs[base][0]),
    [type, category] = useState(""),
    [date, day] = useState(""),
    [filter, search] = useState("");
  async function load() {
    set(await api(base));
  }
  useEffect(() => {
    load().catch((e) => notify(e.message));
  }, []);
  if (!b) return <p role="status">{message || "Loading…"}</p>;
  const people = d.employees
    .filter((e: Row) => e.active)
    .map((e: Row) => ({ ...e, name: e.name + " · #" + e.id }));
  const me = d.me.id;
  function form(
    path: string,
    label: string,
    fields: ReactNode,
    defaults: Row = {},
  ) {
    return (
      <form
        className="flowStack"
        onSubmit={async (e) => {
          e.preventDefault();
          if (busy) return;
          const f = e.currentTarget,
            body: Row = { ...defaults, ...Object.fromEntries(new FormData(f)) };
          for (const k in body) if (body[k] === "") body[k] = null;
          if (path === "claims" || path.endsWith("/payments"))
            body.id = f.dataset.key ||= crypto.randomUUID();
          if (path === "entries") body.billable = body.billable === "yes";
          wait(true);
          notify("");
          try {
            await api(base + "/" + path, body);
            delete f.dataset.key;
            f.reset();
            if (path === "claims") category("");
            if (path === "entries") day(body.worked);
            if (["claims", "entries", "register"].includes(path)) {
              select(tabs[base][0]);
              search("");
            }
            notify("Saved");
            try {
              await load();
            } catch {
              notify("Saved. Refresh to see changes.");
            }
          } catch (e: any) {
            notify(e.message);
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
  const visible = tabs[base].filter(
    (t) => b.staff || !["Register", "Projects", "Categories"].includes(t),
  );
  const toolbar = (
    <div className="row">
      <div className="tabs">
        {visible.map((t) => (
          <button
            key={t}
            aria-pressed={tab === t}
            onClick={() => {
              select(t);
              notify("");
            }}
          >
            {t}
          </button>
        ))}
      </div>
      <div className="flowActions">
        <span role="status">{message}</span>
        <button
          className="text"
          disabled={busy}
          onClick={() =>
            load()
              .then(() => notify("Updated"))
              .catch((e) => notify(e.message))
          }
        >
          <RefreshCw size={15} />
          Refresh
        </button>
      </div>
    </div>
  );
  const empty = (
    <section>
      <p>No records to display.</p>
    </section>
  );
  const match = (...fields: string[]) =>
    fields.join(" ").toLowerCase().includes(filter.trim().toLowerCase());
  const find = (title: string) => (
    <input
      aria-label={title}
      type="search"
      placeholder={title}
      value={filter}
      onChange={(e) => search(e.target.value)}
    />
  );
  let content: ReactNode;
  if (base === "assets") {
    const items: Row[] = b.items.filter((a: Row) =>
      match(a.tag, a.name, a.category, a.custodian, a.state),
    );
    content =
      tab === "Register" ? (
        <section>
          <h2>Register equipment</h2>
          {form(
            "register",
            "Register asset",
            <>
              {field("Asset tag", "tag", {
                maxLength: 50,
                pattern: "[A-Za-z0-9._\\/-]+",
              })}
              {field("Category", "category", {
                list: "equipment",
                maxLength: 60,
              })}
              <datalist id="equipment">
                {["Laptop", "Desktop", "Mobile", "Office equipment"].map(
                  (v) => (
                    <option key={v}>{v}</option>
                  ),
                )}
              </datalist>
              {field("Name or model", "name", { maxLength: 100 })}
              {field("Warranty ends", "warranty", {
                type: "date",
                required: false,
              })}
              {field("Condition", "condition", { maxLength: 250 })}
            </>,
          )}
        </section>
      ) : (
        <>
          {metrics({
            "Total items": b.items.length,
            Issued: b.items.filter((a: Row) => a.state === "Issued").length,
            "Open issues": b.items.filter(
              (a: Row) => !["Available", "Issued"].includes(a.state),
            ).length,
          })}
          {find("Search equipment, tag or custodian")}
          {!items.length && empty}
          {items.map((a) => {
            const mine = a.holder === me,
              issued = a.state === "Issued",
              available = a.state === "Available";
            const actions = [
              ...(issued && mine && !a.acknowledged ? ["Acknowledge"] : []),
              ...(b.staff
                ? available
                  ? ["Assign", "Maintain"]
                  : issued
                    ? ["Transfer", "Return"]
                    : a.state === "Damaged"
                      ? ["Maintain", "Restore"]
                      : ["Restore"]
                : []),
              ...(issued || available ? ["Lost", "Damaged"] : []),
            ];
            return (
              <section key={a.id + a.revision}>
                <div className="row">
                  <h2>
                    {a.name} · {a.tag}
                  </h2>
                  <b>{a.state}</b>
                </div>
                <p>
                  {a.category} · {a.custodian || "Unassigned"}{" "}
                  {issued &&
                    (a.acknowledged
                      ? "· Acknowledged"
                      : "· Awaiting acknowledgement")}
                </p>
                <p>
                  {a.condition_note}{" "}
                  {a.warranty &&
                    " · Warranty " +
                      (a.warranty < b.today ? "expired " : "until ") +
                      a.warranty}
                </p>
                {!!actions.length && (
                  <details>
                    <summary>Update asset</summary>
                    {form(
                      a.id,
                      "Save update",
                      <AssetFields
                        actions={actions}
                        people={people.filter((p: Row) => p.id !== a.holder)}
                      />,
                      { revision: a.revision },
                    )}
                  </details>
                )}
                {b.staff && (
                  <details>
                    <summary>Custody and maintenance history</summary>
                    {b.events
                      .filter((e: Row) => e.asset === a.id)
                      .map((e: Row) => (
                        <p key={e.revision}>
                          {new Date(e.recorded).toLocaleDateString()} ·{" "}
                          {e.action_name} by {e.actor} ·{" "}
                          {e.custodian || "Unassigned"} · {e.condition_note}
                        </p>
                      ))}
                  </details>
                )}
              </section>
            );
          })}
        </>
      );
  } else if (base === "expenses") {
    const selected = b.categories.find((r: Row) => r.id === type);
    const claims: Row[] = b.claims.filter((c: Row) =>
      match(c.name, c.purpose, c.state, c.category, c.center),
    );
    if (tab === "Categories")
      content = (
        <section>
          <h2>Expense policy</h2>
          <p>
            Set a per-claim limit in {b.currency}. Enter a kilometre rate only
            for mileage.
          </p>
          {form(
            "categories",
            "Add category",
            <>
              {field("Name", "name", { maxLength: 80 })}
              {decimal("Claim limit", "limitAmount")}
              {decimal("Rate per km", "perKm", { required: false })}
            </>,
          )}
          {b.categories.map((c: Row) => (
            <p key={c.id}>
              {c.name} · {c.currency} {money(c.ceiling_amount)} maximum{" "}
              {c.per_km && " · " + money(c.per_km) + " / km"}
            </p>
          ))}
        </section>
      );
    else if (tab === "New claim")
      content = (
        <section>
          <h2>Submit expenses</h2>
          <p>
            Upload receipts as Personal files in Documents. Only approved,
            current versions can be attached.
          </p>
          {!b.categories.length ? (
            <p>HR must create a category first.</p>
          ) : (
            form(
              "claims",
              "Submit claim",
              <>
                <label>
                  Category
                  <select
                    required
                    name="category"
                    value={type}
                    onChange={(e) => category(e.target.value)}
                  >
                    <option value="">Choose…</option>
                    {b.categories.map((c: Row) => (
                      <option key={c.id} value={c.id}>
                        {c.name} · {c.currency} {money(c.ceiling_amount)} max{" "}
                        {c.per_km && " · " + money(c.per_km) + "/km"}
                      </option>
                    ))}
                  </select>
                </label>
                {field("Expense date", "incurred", {
                  type: "date",
                  max: b.today,
                  defaultValue: b.today,
                })}
                {selected?.per_km
                  ? decimal("Distance (km)", "distance")
                  : decimal("Amount", "amount", {
                      max: selected?.ceiling_amount,
                    })}
                {field("Business purpose", "purpose", { maxLength: 180 })}
                {field("Cost center", "center", { maxLength: 60 })}
                {pick("Project", "project", b.projects, true)}
                {pick(
                  "Receipt",
                  "receipt",
                  b.receipts.map((r: Row) => ({
                    ...r,
                    name: r.name + " · v" + r.revision,
                  })),
                  true,
                )}
              </>,
            )
          )}
        </section>
      );
    else if (tab === "Summary")
      content = (
        <>
          {!b.claims.length && empty}
          {b.categories.map((t: Row) => {
            const rows = b.claims.filter(
              (c: Row) => c.category === t.name && c.currency === t.currency,
            );
            const sum = (k: string) =>
              money(
                rows.reduce(
                  (v: number, c: Row) => v + Math.round((c[k] || 0) * 100),
                  0,
                ) / 100,
              );
            return rows.length ? (
              <section key={t.id}>
                <h2>
                  {t.name} · {t.currency}
                </h2>
                <p>
                  {rows.length} claims · Requested {sum("amount")} · Approved{" "}
                  {sum("approved")} · Paid {sum("paid")}
                </p>
              </section>
            ) : null;
          })}
        </>
      );
    else
      content = (
        <>
          {metrics({
            "Visible claims": b.claims.length,
            "Awaiting your review": b.claims.filter((r: Row) => r.canReview)
              .length,
            Reimbursed: b.claims.filter((r: Row) => r.state === "Paid").length,
          })}
          {find("Search name, category or status")}
          {!claims.length && empty}
          {claims.map((c) => (
            <section key={c.id + c.state + c.paid}>
              <div className="row">
                <h2>
                  {c.purpose} · {c.currency} {money(c.amount)}
                </h2>
                <b>{c.state}</b>
              </div>
              <p>
                {c.name} · {c.incurred} · {c.category}{" "}
                {c.distance && " · " + c.distance + " km"} · {c.center}{" "}
                {c.project_name && " · " + c.project_name}
              </p>
              {c.reviewed != null && (
                <p>
                  First review {money(c.reviewed)}{" "}
                  {c.approved != null &&
                    " · Approved " +
                      money(c.approved) +
                      " · Paid " +
                      money(c.paid)}
                </p>
              )}
              {c.receipt && (
                <button
                  className="text"
                  onClick={async () => {
                    try {
                      const a = document.createElement("a");
                      a.href = URL.createObjectURL(
                        await api("documents/" + c.receipt + "/download", {}),
                      );
                      a.download = "receipt-" + c.id;
                      a.click();
                      setTimeout(() => URL.revokeObjectURL(a.href), 30000);
                    } catch (e: any) {
                      notify(e.message);
                    }
                  }}
                >
                  Download receipt
                </button>
              )}
              {c.canReview && (
                <details>
                  <summary>
                    {c.state === "Submitted"
                      ? "First review"
                      : "Finance review"}
                  </summary>
                  <p>
                    Enter zero to reject. Decisions are final for this stage.
                  </p>
                  {form(
                    c.id + "/review",
                    "Save decision",
                    decimal("Approved amount", "amount", {
                      min: 0,
                      max: c.reviewed ?? c.amount,
                      defaultValue: c.reviewed ?? c.amount,
                    }),
                    { stage: c.state },
                  )}
                </details>
              )}
              {b.finance &&
                c.employee !== me &&
                ["Approved", "Partial"].includes(c.state) && (
                  <details>
                    <summary>Record reimbursement</summary>
                    <p>
                      Record an external payment. Choose a month only to also
                      add this amount to the payroll simulation. No funds are
                      sent.
                    </p>
                    {form(
                      c.id + "/payments",
                      "Record payment",
                      <>
                        {decimal("Payment amount", "amount", {
                          max: (c.approved - c.paid).toFixed(2),
                        })}
                        {field("Payroll preview (optional)", "previewMonth", {
                          type: "month",
                          required: false,
                        })}
                        {field("Payment reference", "reference", {
                          maxLength: 80,
                        })}
                      </>,
                    )}
                  </details>
                )}
              {b.payments
                .filter((r: Row) => r.claim_id === c.id)
                .map((r: Row) => (
                  <p key={r.reference_code}>
                    {new Date(r.recorded).toLocaleDateString()} ·{" "}
                    {r.reference_code} · {money(r.amount)}{" "}
                    {r.period_start &&
                      " · Payroll preview " + r.period_start.slice(0, 7)}
                  </p>
                ))}
            </section>
          ))}
        </>
      );
  } else {
    const week = monday(date || b.today);
    const rows: Row[] = b.entries.filter((w: Row) => monday(w.worked) === week);
    const tasks = b.tasks
      .filter((t: Row) => t.assigned)
      .map((t: Row) => ({ ...t, name: t.project_name + " · " + t.name }));
    const total = (list: Row[]) => list.reduce((n, r) => n + r.minutes, 0);
    const minutes = (value?: number) =>
      field("Minutes", "minutes", {
        type: "number",
        min: 1,
        max: 1440,
        defaultValue: value,
      });
    const project = pick(
      "Project",
      "project",
      b.projects.map((p: Row) => ({
        ...p,
        name: p.client_name + " · " + p.name,
      })),
    );
    if (tab === "Projects")
      content = (
        <>
          <section>
            <h2>Project setup</h2>
            <details>
              <summary>New client</summary>
              {form(
                "clients",
                "Add client",
                field("Client name", "name", { maxLength: 100 }),
              )}
            </details>
            {!!b.clients.length && (
              <details>
                <summary>New project</summary>
                {form(
                  "create",
                  "Create project",
                  <>
                    {pick("Client", "client", b.clients)}
                    {field("Project name", "name", { maxLength: 100 })}
                    {decimal("Hourly cost in " + b.currency, "hourly", {
                      min: 0,
                    })}
                  </>,
                )}
              </details>
            )}
            {!!b.projects.length && (
              <>
                <details>
                  <summary>Assign team member</summary>
                  {form(
                    "members",
                    "Assign member",
                    <>
                      {project}
                      {pick("Employee", "employee", people)}
                    </>,
                  )}
                </details>
                <details>
                  <summary>New task</summary>
                  {form(
                    "tasks",
                    "Create task",
                    <>
                      {project}
                      {field("Task name", "name", { maxLength: 100 })}
                    </>,
                  )}
                </details>
              </>
            )}
          </section>
          {b.projects.map((p: Row) => (
            <section key={p.id}>
              <h2>
                {p.name} · {p.client_name}
              </h2>
              <p>
                Members ·{" "}
                {b.members
                  .filter((m: Row) => m.project === p.id)
                  .map((m: Row) => m.name)
                  .join(", ") || "None"}
              </p>
              <p>
                Tasks ·{" "}
                {b.tasks
                  .filter((m: Row) => m.project === p.id)
                  .map((m: Row) => m.name)
                  .join(", ") || "None"}
              </p>
            </section>
          ))}
        </>
      );
    else if (tab === "Log time")
      content = (
        <section>
          <h2>Daily time entry</h2>
          <p>
            Use one entry per task, date and billing type. Corrections are
            available until submission.
          </p>
          {tasks.length ? (
            form(
              "entries",
              "Save draft",
              <>
                {pick("Task", "task", tasks)}
                {field("Work date", "worked", {
                  type: "date",
                  max: b.today,
                  defaultValue: b.today,
                })}
                {minutes()}
                <label>
                  Billing
                  <select name="billable">
                    <option value="no">Non-billable</option>
                    <option value="yes">Billable</option>
                  </select>
                </label>
                {field("Work completed", "description", { maxLength: 300 })}
              </>,
            )
          ) : (
            <p>No assigned tasks. Ask HR to add you to a project with tasks.</p>
          )}
        </section>
      );
    else {
      const approved = rows.filter((w) => w.state === "Approved");
      content = (
        <>
          <section>
            <div className="row">
              <h2>Week of {week}</h2>
              <label>
                Choose a date
                <input
                  type="date"
                  value={date || b.today}
                  onChange={(e) => day(e.target.value)}
                />
              </label>
            </div>
          </section>
          {metrics({
            Declared: hours(total(rows)),
            Approved: hours(total(approved)),
            "Approved billable": hours(
              total(approved.filter((w) => w.billable)),
            ),
          })}
          {tab === "Reports" ? (
            <>
              <section>
                <h2>Approved work by project</h2>
                <p>
                  Billable share is based on approved minutes. Hours reflect
                  declared work only.
                </p>
                {Array.from(new Set(approved.map((w) => w.project))).map(
                  (id) => {
                    const group = approved.filter((w) => w.project === id),
                      first = group[0];
                    return (
                      <div className="payEntry" key={id}>
                        <b>
                          {first.project_name} · {hours(total(group))}
                        </b>
                        <p>
                          {Math.round(
                            (100 * total(group.filter((w) => w.billable))) /
                              total(group),
                          )}
                          % billable{" "}
                          {b.staff &&
                            " · " +
                              first.currency +
                              " " +
                              money(
                                group.reduce(
                                  (s, w) => s + Math.round(w.cost * 100),
                                  0,
                                ) / 100,
                              ) +
                              " cost"}
                        </p>
                        {Array.from(new Set(group.map((w) => w.employee))).map(
                          (emp) => {
                            const list = group.filter(
                              (w) => w.employee === emp,
                            );
                            return (
                              <p key={emp}>
                                {list[0].name} · {hours(total(list))}
                              </p>
                            );
                          },
                        )}
                      </div>
                    );
                  },
                )}
                {!approved.length && <p>No approved time this week.</p>}
              </section>
            </>
          ) : (
            <>
              {!rows.length && empty}
              {rows.map((w) => {
                const path = "entries/" + w.id;
                const action = (
                  a: string,
                  label: string,
                  fields: ReactNode = null,
                ) =>
                  form(path, label, fields, {
                    action: a,
                    revision: w.revision,
                  });
                return (
                  <section key={w.id + w.revision}>
                    <div className="row">
                      <h2>
                        {w.project_name} · {w.task_name}
                      </h2>
                      <b>{w.state}</b>
                    </div>
                    <p>
                      {w.name} · {w.worked} · {hours(w.minutes)} ·{" "}
                      {w.billable ? "Billable" : "Non-billable"}
                    </p>
                    <p>{w.description}</p>
                    {w.feedback && <p>Reviewer · {w.feedback}</p>}
                    {w.employee === me &&
                      ["Draft", "Returned"].includes(w.state) && (
                        <>
                          {w.state === "Draft" &&
                            action("Submit", "Submit time")}
                          <details>
                            <summary>Correct entry</summary>
                            {action(
                              "Correct",
                              "Save correction",
                              <>
                                {minutes(w.minutes)}
                                {field("Work completed", "note", {
                                  defaultValue: w.description,
                                  maxLength: 300,
                                })}
                              </>,
                            )}
                          </details>
                        </>
                      )}
                    {w.canReview && (
                      <>
                        {action("Approve", "Approve time")}
                        <details>
                          <summary>Request correction</summary>
                          {action(
                            "Return",
                            "Return entry",
                            field("Reason", "note", { maxLength: 300 }),
                          )}
                        </details>
                      </>
                    )}
                  </section>
                );
              })}
            </>
          )}
        </>
      );
    }
  }
  return (
    <div className="timeOffice development">
      {toolbar}
      <div className="timeOffice" key={tab}>
        {content}
      </div>
    </div>
  );
}
