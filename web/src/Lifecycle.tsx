import { useEffect, useState, type ReactNode } from "react";
import { RefreshCw } from "lucide-react";
type Row = Record<string, any>;
type Props = {
  base: string;
  d: Row;
  go: (page: string) => void;
  api: (path: string, body?: Row) => Promise<any>;
};
function field(title: string, name: string, props: Row = {}) {
  return (
    <label>
      {title}
      <input required name={name} {...props} />
    </label>
  );
}
function date(title: string, name: string, min: string, props: Row = {}) {
  return field(title, name, { type: "date", min, ...props });
}
function money(title: string, name: string) {
  return field(title, name, { type: "number", min: 0, step: "0.01" });
}
function select(title: string, name: string, options: string[]) {
  return (
    <label>
      {title}
      <select required name={name} defaultValue="">
        <option value="">Choose…</option>
        {options.map((x) => (
          <option key={x}>{x}</option>
        ))}
      </select>
    </label>
  );
}
function metric(data: Row) {
  return (
    <div className="leaveCards">
      {Object.entries(data).map(([title, n]) => (
        <section key={title}>
          <p>{title}</p>
          <strong>{n}</strong>
        </section>
      ))}
    </div>
  );
}
function cash(unit: string, value: number) {
  return (
    unit +
    " " +
    value.toLocaleString(undefined, {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })
  );
}
const empty = (
  <section>
    <p>No records to display.</p>
  </section>
);
export function Lifecycle({ base, api, d, go }: Props) {
  const [b, set] = useState<Row>(),
    [busy, wait] = useState(false),
    [msg, say] = useState(""),
    [tab, view] = useState(0);
  async function load() {
    set(await api(base));
  }
  useEffect(() => {
    load().catch((e) => say(e.message));
  }, []);
  function form(
    path: string,
    label: string,
    children: ReactNode = null,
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
          for (const key of ["critical", "rehire"])
            if (key in body) body[key] = body[key] === "Yes";
          wait(true);
          say("");
          try {
            await api(base + path, body);
            f.reset();
            say("Saved");
            view(0);
            try {
              await load();
            } catch {
              set(undefined);
              say("Saved. Refresh to reload.");
            }
          } catch (e: any) {
            say(e.message);
          } finally {
            wait(false);
          }
        }}
      >
        {children && <div className="timeFields">{children}</div>}
        <button className="primary" disabled={busy}>
          {label}
        </button>
      </form>
    );
  }
  const names =
    base === "benefits"
      ? ["Plans", ...(b?.staff ? ["New plan"] : [])]
      : base === "exits"
        ? ["Checklist", "Request exit", "History"]
        : ["Staffing", "New position", "Skills"];
  const me: number = d.me.id;
  let content: ReactNode;
  if (!b) content = null;
  else if (base === "benefits") {
    content =
      tab === 1 ? (
        <section>
          <h2>Publish benefit plan</h2>
          <p>
            Enrollment must close by the first day of coverage. Contributions
            are estimates only.
          </p>
          {form(
            "",
            "Publish plan",
            <>
              {field("Plan name", "title", { maxLength: 100 })}
              {select("Employment type", "eligibility", [
                "All",
                "Permanent",
                "Temporary",
                "Contract",
                "Intern",
              ])}
              {money("Monthly contribution · " + b.currency, "monthly")}
              {date("Enrollment opens", "opens", "", { defaultValue: b.today })}
              {date("Enrollment closes", "closes", b.today)}
              {date("Coverage starts", "starts", b.today)}
              {date("Coverage ends", "ends", b.today)}
            </>,
          )}
        </section>
      ) : (
        <>
          {metric({
            Plans: b.plans.length,
            "Available to you": b.plans.filter(
              (r: Row) => r.eligible && !r.elected,
            ).length,
            "Your selections": b.plans.filter((r: Row) => r.elected).length,
          })}
          {!b.plans.length && empty}
          {b.plans.map((r: Row) => (
            <section key={r.id}>
              <div className="row">
                <h2>{r.title}</h2>
                <b>
                  {r.elected
                    ? r.ends < b.today
                      ? "Expired"
                      : "Selected"
                    : r.eligible
                      ? "Eligible"
                      : b.today < r.opens
                        ? "Upcoming"
                        : b.today > r.closes
                          ? "Closed"
                          : "Ineligible"}
                </b>
              </div>
              <p>
                {cash(r.currency, r.monthly)} per month · {r.eligibility}{" "}
                employment types
              </p>
              <p>
                Enrollment · {r.opens} – {r.closes}
              </p>
              <p>
                Coverage · {r.starts} – {r.ends}
              </p>
              {b.staff && <p>Company selections · {r.selections}</p>}
              {r.elected ? (
                <p>
                  Selected {r.elected} · {r.dependents} dependents
                </p>
              ) : (
                r.eligible && (
                  <details>
                    <summary>Select plan</summary>
                    <p>
                      Selection is final for this period. This local record does
                      not start insurance or deduct pay.
                    </p>
                    {form(
                      "/" + r.id + "/enroll",
                      "Confirm enrollment",
                      field("Dependent count", "dependents", {
                        type: "number",
                        min: 0,
                        max: 99,
                        defaultValue: 0,
                      }),
                    )}
                  </details>
                )
              )}
            </section>
          ))}
        </>
      );
  } else if (base === "planning") {
    const vacancies = (r: Row) => Math.max(0, r.seats - r.projected);
    content =
      tab === 1 ? (
        <section>
          <h2>Plan a position</h2>
          <p>
            Use the employee job title to match current staff. The budget covers
            all planned seats.
          </p>
          {form(
            "",
            "Save position",
            <>
              {select(
                "Department",
                "department",
                d.departments.map((e: Row) => e.name),
              )}
              {field("Job title", "title", { maxLength: 80 })}
              {date("Forecast date", "horizon", b.today)}
              {field("Planned seats", "seats", { type: "number", min: 1 })}
              {money("Budget · " + b.currency, "budget")}
              {select("Critical role", "critical", ["No", "Yes"])}
            </>,
          )}
        </section>
      ) : tab === 2 ? (
        <section>
          <h2>Training skills</h2>
          <p>Based on completed courses. Proficiency is not assessed.</p>
          {!b.skills.length && <p>No completed training.</p>}
          {b.skills.map((s: Row) => (
            <p key={s.id + s.skill}>
              {s.name} · {s.skill}
            </p>
          ))}
          <button className="text" onClick={() => go("opportunities")}>
            Internal roles
          </button>
        </section>
      ) : (
        <>
          {metric({
            "Position forecasts": b.targets.length,
            "Critical roles": b.targets.filter((r: Row) => r.critical).length,
            "Forecasts with vacancies": b.targets.filter(
              (r: Row) => vacancies(r) > 0,
            ).length,
          })}
          {!b.targets.length && empty}
          {b.targets.map((r: Row) => (
            <section key={r.id}>
              <div className="row">
                <h2>
                  {r.title} · {r.department}
                </h2>
                <b>
                  {r.critical ? "Critical · " : ""}
                  {r.horizon}
                </b>
              </div>
              <p>
                {r.projected} projected · {r.seats} planned · {vacancies(r)}{" "}
                vacancies
              </p>
              <p>Staffing budget · {cash(r.currency, r.budget)}</p>
              {r.critical && b.admin && (
                <details>
                  <summary>Private succession plan</summary>
                  <p>Only you can see your nominations.</p>
                  {b.succession
                    .filter((s: Row) => s.position_id === r.id)
                    .map((s: Row, i: number) => (
                      <p key={i}>
                        {s.name} · {s.readiness}
                      </p>
                    ))}
                  {form(
                    "/" + r.id + "/succession",
                    "Add nomination",
                    <>
                      <label>
                        Candidate
                        <select name="candidate" required defaultValue="">
                          <option value="">Choose…</option>
                          {d.employees
                            .filter((e: Row) => e.active && e.id !== me)
                            .map((e: Row) => (
                              <option key={e.id} value={e.id}>
                                {e.name} · #{e.id}
                              </option>
                            ))}
                        </select>
                      </label>
                      {select("Readiness", "readiness", [
                        "Ready now",
                        "Developing",
                        "Long term",
                      ])}
                    </>,
                  )}
                </details>
              )}
            </section>
          ))}
        </>
      );
  } else {
    const rows = b.rows.filter(
      (r: Row) => ["Requested", "Scheduled"].includes(r.state) === (tab === 0),
    );
    content =
      tab === 1 ? (
        <section>
          <h2>Submit resignation</h2>
          <p>
            Access ends after your approved last day in {b.zone}. You may
            withdraw before approval.
          </p>
          {form(
            "",
            "Submit request",
            <>
              {date("Requested last day", "lastDay", b.today)}
              {field("Reason", "reason", { maxLength: 400 })}
            </>,
          )}
        </section>
      ) : (
        <>
          {!rows.length && empty}
          {rows.map((r: Row) => {
            const mine = r.employee === me,
              manage = b.admin && !mine;
            const act = (
              action: string,
              title: string,
              fields: ReactNode = null,
            ) => form("/" + r.id, title, fields, { action });
            return (
              <section key={r.id + r.state}>
                <div className="row">
                  <h2>{r.name}</h2>
                  <b>{r.state}</b>
                </div>
                <p>
                  Submitted {r.submitted} · Last day {r.last_day} ·{" "}
                  {(Date.parse(r.last_day) - Date.parse(r.submitted)) /
                    86400000}{" "}
                  calendar days’ notice
                </p>
                <p>{r.reason}</p>
                {r.state === "Requested" &&
                  (mine
                    ? act("Withdraw", "Withdraw request")
                    : manage && (
                        <details>
                          <summary>Review request</summary>
                          <p>
                            Confirm the agreed date. Shortening the notice
                            period waives the remaining days. Scheduling ends
                            access at midnight after this day in {b.zone} and
                            cannot be undone here.
                          </p>
                          {act(
                            "Schedule",
                            "Approve and schedule",
                            date("Agreed last day", "lastDay", b.today, {
                              defaultValue: r.last_day,
                              max: r.last_day,
                            }),
                          )}
                          {act("Decline", "Decline request")}
                        </details>
                      ))}
                {r.cutoff && (
                  <>
                    <p>
                      Account cutoff · {new Date(r.cutoff).toISOString()}{" "}
                      {r.expired ? "· Access ended" : ""}
                    </p>
                    <p>
                      {r.outstanding} assets outstanding · {r.reports} direct
                      reports
                    </p>
                    <button className="text" onClick={() => go("assets")}>
                      Review assets
                    </button>
                    <p>
                      Department · {r.department_done ? "Cleared" : "Pending"} ·
                      Finance · {r.finance_done ? "Cleared" : "Pending"}
                    </p>
                    {r.handover && <p>Handover · {r.handover}</p>}
                    {r.interview && <p>Interview · {r.interview}</p>}
                    {r.finance_done && (
                      <p>
                        Simulation · Settlement {cash(r.currency, r.settlement)}{" "}
                        · Leave encashment {cash(r.currency, r.encashment)}
                      </p>
                    )}
                    {r.state === "Scheduled" && mine && (
                      <>
                        {!r.handover &&
                          act(
                            "Handover",
                            "Confirm handover",
                            field("Knowledge transfer notes", "note", {
                              maxLength: 500,
                            }),
                          )}
                        {!r.interview &&
                          act(
                            "Interview",
                            "Submit interview",
                            field("Exit interview feedback", "note", {
                              maxLength: 500,
                            }),
                          )}
                      </>
                    )}
                    {r.state === "Scheduled" && manage && (
                      <>
                        {r.expired &&
                          !r.handover &&
                          act(
                            "VerifyHandover",
                            "Record verified handover",
                            field("Evidence of completed transfer", "note", {
                              maxLength: 470,
                            }),
                          )}
                        {r.handover &&
                          !r.department_done &&
                          act("Department", "Record department clearance")}
                        {!r.finance_done && (
                          <details>
                            <summary>Finance review</summary>
                            <p>
                              Record reviewed simulation amounts in {r.currency}
                              . No funds will be transferred.
                            </p>
                            {act(
                              "Finance",
                              "Record finance clearance",
                              <>
                                {money("Settlement", "settlement")}
                                {money("Leave encashment", "encashment")}
                              </>,
                            )}
                          </details>
                        )}
                        {r.expired &&
                          r.department_done &&
                          r.finance_done &&
                          !r.reports &&
                          !r.outstanding &&
                          act(
                            "Archive",
                            "Archive exit",
                            select("Eligible for rehire", "rehire", [
                              "Yes",
                              "No",
                            ]),
                          )}
                      </>
                    )}
                    {r.state === "Archived" && manage && (
                      <>
                        <p>Eligible for rehire · {r.rehire ? "Yes" : "No"}</p>
                        <details>
                          <summary>Review letter drafts</summary>
                          <h3>Experience letter · Draft</h3>
                          <p>
                            {r.name} worked at {d.settings.display_name} from{" "}
                            {r.joined} through {r.last_day}. The recorded role
                            was {r.title}.
                          </p>
                          <h3>Relieving letter · Draft</h3>
                          <p>
                            {d.settings.display_name} confirms that {r.name} was
                            released from duties on {r.last_day} following
                            completion of the exit checklist.
                          </p>
                          <p>
                            Verify dates and authority before issuing either
                            letter.
                          </p>
                        </details>
                      </>
                    )}
                  </>
                )}
              </section>
            );
          })}
        </>
      );
  }
  return (
    <div className="timeOffice development">
      <div className="row">
        <div className="tabs">
          {names.map((n, i) => (
            <button
              key={n}
              aria-pressed={tab === i}
              onClick={() => {
                view(i);
                say("");
              }}
            >
              {n}
            </button>
          ))}
        </div>
        <div className="flowActions">
          <span role="status">{msg || (!b ? "Loading…" : "")}</span>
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
