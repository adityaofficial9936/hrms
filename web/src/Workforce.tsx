import { useState, type ReactNode } from "react";
import {
  Building2,
  Network,
  Settings2,
  Plus,
  Users,
  ChevronRight,
} from "lucide-react";
type Row = Record<string, any>;
type Dialog = {
  title: string;
  body: ReactNode;
  path?: string;
  submit?: string;
  patch?: boolean;
};
type Open = (dialog: Dialog) => void;
const choices = [
  "Office",
  "Legal entity",
  "Designation",
  "Grade",
  "Business unit",
  "Cost center",
  "Policy",
  "Holiday",
  "Custom field",
];
const personal = {
  phone: "Phone",
  emergency: "Emergency contact",
  education: "Education",
  previous_employment: "Previous employment",
  skills: "Skills",
};
const days = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
const code = (r: Row) => r.employee_code || "EMP-" + r.id;
function Settings({ settings: s }: { settings: Row }) {
  return (
    <>
      <label>
        Company display name
        <input
          name="display_name"
          required
          maxLength={100}
          defaultValue={s.display_name}
        />
      </label>
      <div className="pair">
        <label>
          Time zone
          <input name="zone" list="zones" defaultValue={s.zone} required />
          <datalist id="zones">
            {Intl.supportedValuesOf("timeZone").map((z) => (
              <option key={z}>{z}</option>
            ))}
          </datalist>
        </label>
        <label>
          Salary record currency
          <input
            name="currency"
            required
            pattern="[A-Z]{3}"
            defaultValue={s.currency}
          />
        </label>
      </div>
      <div className="pair">
        <label>
          Financial year begins
          <select name="fiscal_start" defaultValue={s.fiscal_start}>
            {Array.from({ length: 12 }, (_, i) => (
              <option key={i} value={i + 1}>
                {new Date(2026, i, 1).toLocaleString("en", { month: "long" })}
              </option>
            ))}
          </select>
        </label>
        <label>
          New employee ID prefix
          <input
            required
            name="prefix"
            pattern="[A-Z][A-Z0-9]{1,11}"
            defaultValue={s.prefix}
          />
        </label>
      </div>
      <fieldset className="week">
        <legend>Working days</legend>
        {days.map((day, i) => (
          <label key={day}>
            <input
              type="checkbox"
              name="working_days"
              value={i + 1}
              defaultChecked={s.working_days.includes(i + 1)}
            />
            {day}
          </label>
        ))}
      </fieldset>
      <small>
        These settings describe your organization. Existing attendance, leave
        and simulated payroll rules are unchanged.
      </small>
    </>
  );
}
export function DepartmentFields({
  teams,
  row,
}: {
  teams: string[];
  row?: Row;
}) {
  return (
    <>
      <label>
        Department name
        <input
          required
          name="name"
          maxLength={80}
          defaultValue={row?.name}
          readOnly={!!row}
        />
      </label>
      <label>
        Parent department
        <select name="parent" defaultValue={row?.parent_name || ""}>
          <option value="">Top level</option>
          {teams
            .filter((n) => n !== row?.name)
            .map((n) => (
              <option key={n}>{n}</option>
            ))}
        </select>
      </label>
    </>
  );
}
export function Organization({
  settings: s,
  items,
  active,
  open,
  admin,
  profile,
}: {
  settings: Row;
  items: Row[];
  active: Row[];
  open: Open;
  admin: boolean;
  profile: (r: Row) => void;
}) {
  const [kind, choose] = useState("Office"),
    [focus, select] = useState(0),
    [query, search] = useState("");
  const manager = active.find((e) => e.id === focus);
  const filter = items.filter((i) => i.kind === kind);
  const ids = new Set(active.map((x) => x.id));
  const direct = new Map<number, number>();
  for (const e of active)
    direct.set(e.manager_id, (direct.get(e.manager_id) || 0) + 1);
  const visible = active.filter((e) =>
    query
      ? e.name.toLowerCase().includes(query.toLowerCase())
      : manager
        ? e.manager_id === focus
        : !ids.has(e.manager_id),
  );
  const edit = (item?: Row) =>
    open({
      title: (item ? "Edit " : "Add ") + kind.toLowerCase(),
      path: "organization/items",
      body: (
        <>
          <input type="hidden" name="kind" value={kind} />
          <label>
            {kind} name
            <input
              name="name"
              required
              maxLength={100}
              defaultValue={item?.name}
              readOnly={!!item}
            />
          </label>
          {kind === "Holiday" ? (
            <label>
              Date
              <input
                type="date"
                required
                name="details"
                defaultValue={item?.details}
              />
            </label>
          ) : (
            <label>
              {kind === "Office" ? "Address" : "Details"}
              <textarea
                name="details"
                rows={5}
                maxLength={1600}
                defaultValue={item?.details}
                required={kind === "Policy"}
              />
            </label>
          )}
          <small>Visible to everyone in this company.</small>
        </>
      ),
    });
  return (
    <div className="workforce">
      <div className="row">
        <div>
          <h1>{s.display_name}</h1>
          <p>
            {s.zone} · {s.currency} ·{" "}
            {s.working_days.map((i: number) => days[i - 1]).join(", ")}
          </p>
        </div>
        {admin && (
          <button
            className="primary"
            onClick={() =>
              open({
                title: "Company settings",
                path: "organization/settings",
                body: <Settings settings={s} />,
              })
            }
          >
            <Settings2 />
            Company settings
          </button>
        )}
      </div>
      <section className="catalog">
        <div className="categories">
          {choices.map((k) => (
            <button key={k} aria-pressed={kind === k} onClick={() => choose(k)}>
              {k}
              <small>{items.filter((i) => i.kind === k).length}</small>
            </button>
          ))}
        </div>
        <div className="catalogItems">
          <div className="row">
            <h2>{kind} directory</h2>
            {admin && (
              <button className="text" onClick={() => edit()}>
                <Plus />
                Add {kind.toLowerCase()}
              </button>
            )}
          </div>
          {!filter.length && (
            <div className="blank">
              <Building2 />
              <p>No {kind.toLowerCase()} entries yet</p>
            </div>
          )}
          {filter.map((i) => (
            <div key={i.id} className="line row">
              <div>
                <b>{i.name}</b>
                <p>{i.details}</p>
              </div>
              {admin && (
                <button className="text" onClick={() => edit(i)}>
                  Edit
                </button>
              )}
            </div>
          ))}
        </div>
      </section>
      <section>
        <div className="row">
          <h2>Reporting structure</h2>
          <input
            type="search"
            placeholder="Find a team member"
            value={query}
            onChange={(e) => search(e.target.value)}
          />
        </div>
        <div className="crumb">
          <button
            className="text"
            onClick={() => {
              select(0);
              search("");
            }}
          >
            <Network />
            Top level
          </button>
          {manager && (
            <>
              <ChevronRight />
              {manager.name}
              <button
                className="text"
                onClick={() => {
                  select(manager.manager_id || 0);
                  search("");
                }}
              >
                Up one level
              </button>
            </>
          )}
        </div>
        <div className="tree">
          {visible.map((r) => {
            const reports = direct.get(r.id) || 0;
            return (
              <div className="node" key={r.id}>
                <button onClick={() => profile(r)}>{r.name}</button>
                <small>
                  {r.title} · {r.department}
                </small>
                {reports > 0 && (
                  <button
                    className="text"
                    onClick={() => {
                      select(r.id);
                      search("");
                    }}
                  >
                    <Users />
                    {reports} direct {reports === 1 ? "report" : "reports"}
                    <ChevronRight />
                  </button>
                )}
              </div>
            );
          })}
        </div>
        {!visible.length && <p>No matching reports</p>}
      </section>
    </div>
  );
}

export function ImportFields({ shared }: { shared: boolean }) {
  const [csv, set] = useState(""),
    [message, error] = useState("");
  return (
    <>
      <p>
        Import up to 500 employees. Use existing departments and dates in
        YYYY-MM-DD format.
      </p>
      <a
        download="peoplecore-template.csv"
        href="data:text/csv;charset=utf-8,name%2Cemail%2Cdepartment%2Ctitle%2Cjoined%0A"
      >
        Download CSV template
      </a>
      <label>
        CSV file
        <input
          required
          type="file"
          accept=".csv"
          onChange={async (e) => {
            const file = e.target.files?.[0];
            set("");
            error("");
            if (!file) return;
            if (file.size > 250000) {
              error("Choose a CSV under 250 KB.");
              return;
            }
            try {
              set(await file.text());
            } catch {
              error("File could not be read.");
            }
          }}
        />
      </label>
      <input type="hidden" value={csv} name="csv" />
      {message && <p className="error">{message}</p>}
      {csv && <pre>{csv.split("\n").slice(0, 4).join("\n")}</pre>}
      <small>
        Exact repeats are skipped. A conflicting row cancels the entire import.{" "}
        {shared
          ? "New members activate using work email."
          : "Pilot imports create directory records without login credentials."}
      </small>
    </>
  );
}

export function Assignment({
  r,
  active,
  items,
}: {
  r: Row;
  active: Row[];
  items: Row[];
}) {
  return (
    <>
      <p>
        {r.name} · {code(r)}
      </p>
      <input type="hidden" name="revision" value={r.revision} />
      <label>
        Reporting manager
        <select name="manager_id" defaultValue={r.manager_id || ""}>
          <option value="">No manager</option>
          {active
            .filter((x) => x.id !== r.id)
            .map((x) => (
              <option key={x.id} value={x.id}>
                {x.name} · {code(x)}
              </option>
            ))}
        </select>
      </label>
      <div className="pair">
        <label>
          Employment type
          <select name="employment_type" defaultValue={r.employment_type}>
            {["Permanent", "Temporary", "Contract", "Intern"].map((t) => (
              <option key={t}>{t}</option>
            ))}
          </select>
        </label>
        <label>
          Probation ends
          <input
            type="date"
            name="probation_end"
            defaultValue={r.probation_end || ""}
          />
        </label>
      </div>
      <div className="pair">
        {Object.entries({
          office: "Office",
          legal_entity: "Legal entity",
          grade: "Grade",
          business_unit: "Business unit",
          cost_center: "Cost center",
        }).map(([key, kind]) => (
          <label key={key}>
            {kind}
            <select name={key} defaultValue={r[key] || ""}>
              <option value="">Unassigned</option>
              {items
                .filter((i) => i.kind === kind)
                .map((i) => (
                  <option key={i.id}>{i.name}</option>
                ))}
            </select>
          </label>
        ))}
      </div>
      <small>Manage these options in Organization.</small>
    </>
  );
}
function RecordFields() {
  const [kind, set] = useState("Contract");
  return (
    <>
      <label>
        Record type
        <select name="kind" value={kind} onChange={(e) => set(e.target.value)}>
          {[
            "Contract",
            "Confirmation",
            "Salary revision",
            "Bank ending",
            "ID ending",
            "Custom field",
          ].map((k) => (
            <option key={k}>{k}</option>
          ))}
        </select>
      </label>
      <label>
        Effective date
        <input type="date" name="effective" required />
      </label>
      {kind === "Salary revision" && (
        <label>
          Annual amount
          <input type="number" min=".01" step=".01" name="amount" required />
        </label>
      )}
      <label>
        {kind.endsWith("ending")
          ? "Last four digits only"
          : kind === "Custom field"
            ? "Field=value"
            : "Details"}
        <input
          key={kind}
          name="details"
          required
          maxLength={kind.endsWith("ending") ? 4 : 500}
          pattern={kind.endsWith("ending") ? "[0-9]{4}" : undefined}
        />
      </label>
      <small>
        Visible to the employee and HR. Never include full bank or identity
        numbers.
      </small>
    </>
  );
}
function Contact({ data }: { data?: Row }) {
  return (
    <div>
      {Object.entries(personal).map(([key, label]) => (
        <p key={key}>
          <b>{label}</b> · {data?.[key] || "—"}
        </p>
      ))}
    </div>
  );
}
export function Profile({
  r,
  detail,
  self,
  hr,
  open,
  manager,
  canEdit,
}: {
  r: Row;
  detail?: Row;
  self: boolean;
  hr: boolean;
  open: Open;
  manager?: Row;
  canEdit: boolean;
}) {
  const [tab, select] = useState("Overview");
  const pending = detail?.changes.find((c: Row) => c.status === "Pending");
  const current = detail?.current[0];
  return (
    <div className="profile">
      <p>
        {code(r)} · {r.title}
      </p>
      <div className="tabs">
        {(detail
          ? ["Overview", "Personal", "History", "Records"]
          : ["Overview"]
        ).map((t) => (
          <button
            type="button"
            key={t}
            aria-pressed={tab === t}
            onClick={() => select(t)}
          >
            {t}
            {t === "Personal" && pending ? " •" : ""}
          </button>
        ))}
      </div>
      {tab === "Overview" && (
        <dl>
          {Object.entries({
            "Work email": r.email,
            Department: r.department,
            "Reports to": manager?.name,
            Joined: r.joined,
            Type: r.employment_type,
            Status: r.active ? "Active" : "Inactive",
            Probation: r.probation_end,
            Office: r.office,
            "Legal entity": r.legal_entity,
            Grade: r.grade,
            "Business unit": r.business_unit,
            "Cost center": r.cost_center,
          }).map(([k, v]) => (
            <div key={k}>
              <dt>{k}</dt>
              <dd>{v || "—"}</dd>
            </div>
          ))}
        </dl>
      )}
      {tab === "Personal" && (
        <>
          <Contact data={current} />
          {self && !pending && (
            <button
              type="button"
              className="text"
              onClick={() =>
                open({
                  title: "Request profile changes",
                  path: "profiles/me/changes",
                  submit: "Send for review",
                  body: (
                    <>
                      {Object.entries(personal).map(([key, label]) => (
                        <label key={key}>
                          {label}
                          <input
                            name={key}
                            maxLength={
                              key === "phone"
                                ? 40
                                : key === "emergency"
                                  ? 200
                                  : 500
                            }
                            defaultValue={current?.[key] || ""}
                          />
                        </label>
                      ))}
                    </>
                  ),
                })
              }
            >
              Request changes
            </button>
          )}
          {pending && (
            <div className="node">
              <h2>Awaiting review</h2>
              <Contact data={pending} />
              {hr && !self && (
                <div className="row">
                  {["Approved", "Rejected"].map((action) => (
                    <button
                      key={action}
                      type="button"
                      className="text"
                      onClick={() =>
                        open({
                          title:
                            action === "Approved"
                              ? "Approve changes"
                              : "Reject changes",
                          path: "profiles/changes/" + pending.id + "/" + action,
                          submit: "Confirm",
                          body: <Contact data={pending} />,
                        })
                      }
                    >
                      {action === "Approved" ? "Approve" : "Reject"}
                    </button>
                  ))}
                </div>
              )}
            </div>
          )}
        </>
      )}
      {tab === "History" && (
        <>
          {!detail?.history.length && <p>No changes recorded yet.</p>}
          {detail?.history.map((h: Row, i: number) => (
            <div className="line" key={i}>
              <small>{new Date(h.created).toLocaleString()}</small>
              <b>{h.event}</b>
              <p>{h.details}</p>
            </div>
          ))}
        </>
      )}
      {tab === "Records" && (
        <>
          {!self && canEdit && (
            <button
              type="button"
              className="text"
              onClick={() =>
                open({
                  title: "Add personnel record",
                  path: "profiles/" + r.id + "/records",
                  body: <RecordFields />,
                })
              }
            >
              <Plus />
              Add record
            </button>
          )}
          {!detail?.records.length && <p>No personnel records.</p>}
          {detail?.records.map((entry: Row, i: number) => (
            <div key={i} className="line">
              <b>
                {entry.kind} · {entry.effective}
              </b>
              <p>
                {entry.details}{" "}
                {entry.amount ? entry.currency + " " + entry.amount : ""}
              </p>
            </div>
          ))}
        </>
      )}
    </div>
  );
}
