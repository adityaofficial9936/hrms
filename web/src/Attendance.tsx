import { useState, useEffect, type FormEvent } from "react";
import { Clock3, Download, RefreshCw } from "lucide-react";
type Row = Record<string, any>;
const stamp = (value: string, zone: string) =>
  value
    ? new Intl.DateTimeFormat("en-GB", {
        day: "numeric",
        month: "short",
        hour: "2-digit",
        minute: "2-digit",
        timeZone: zone,
      }).format(new Date(value))
    : "Open";
const duration = (m: number) =>
  m == null ? "—" : Math.floor(m / 60) + "h " + (m % 60) + "m";
function save(rows: Row[], title: string) {
  const keys = Object.keys(rows[0]);
  const csv = [keys, ...rows.map((r) => keys.map((k) => r[k]))]
    .map((row) =>
      row
        .map(
          (v) =>
            '"' +
            String(v ?? "")
              .replace(/^([\s]*[=+@-])/, "'$1")
              .replaceAll('"', '""') +
            '"',
        )
        .join(","),
    )
    .join("\r\n");
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([csv], { type: "text/csv" }));
  a.download = title + ".csv";
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
}
export function Attendance({
  api,
  d,
  refresh,
}: {
  api: (path: string, body?: Row) => Promise<any>;
  d: Row;
  refresh: () => Promise<void>;
}) {
  const [data, set] = useState<Row>(),
    [tab, select] = useState("Daily report"),
    [search, filter] = useState(""),
    [busy, wait] = useState(false),
    [message, notify] = useState(""),
    [remote, mode] = useState(false),
    [category, choose] = useState("Manual"),
    [limit, more] = useState(20);
  const admin = d.me.access_role === "ADMIN",
    staff = admin || d.me.access_role === "HR";
  async function load(from = "") {
    set(await api("attendance" + (from ? "?from=" + from : "")));
  }
  useEffect(() => {
    load().catch((e) => notify(e.message));
  }, []);
  async function send(path: string, body: Row = {}, form?: HTMLFormElement) {
    wait(true);
    notify("");
    try {
      if (!navigator.onLine)
        throw Error("Offline. Reconnect and refresh before recording time.");
      const n = await api("attendance/" + path, body);
      form?.reset();
      notify(typeof n === "number" ? n + " assignments published" : "Saved");
      await load(data?.from);
      await refresh();
    } catch (e: any) {
      notify(e.message);
      await load(data?.from).catch(() => {});
    } finally {
      wait(false);
    }
  }
  if (!data) return <p role="status">{message || "Loading attendance…"}</p>;
  const current = data.current[0];
  const form = (path: string) => (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const f = e.currentTarget,
      fd = new FormData(f),
      b: Row = Object.fromEntries(fd);
    if (path === "roster") {
      b.employees = fd.getAll("employees").map(Number);
      b.grace = Number(b.grace);
      b.rest = Number(b.rest);
      b.flexible = !!b.flexible;
      b.includeOff = !!b.includeOff;
    }
    if (path === "events") b.annual = !!b.annual;
    if (path === "requests") {
      b.category = category;
      b.day = category === "Checkout" ? current.work_day : b.start.slice(0, 10);
      if (category === "Checkout") b.start = current.arrival;
    }
    send(path, b, f);
  };
  const calendar = [
    ...data.events,
    ...d.catalog
      .filter((i: Row) => i.kind === "Holiday")
      .map((i: Row) => ({
        event_day: i.details,
        title: i.name,
        category: "Holiday",
        office: "",
      })),
  ]
    .flatMap((e) => {
      const days = e.annual
        ? [data.from.slice(0, 4), data.until.slice(0, 4)].map(
            (y) => y + e.event_day.slice(4),
          )
        : [e.event_day];
      return [...new Set(days)]
        .filter(
          (day) =>
            day >= e.event_day &&
            day >= data.from &&
            day <= data.until &&
            new Date(day).toISOString().startsWith(day),
        )
        .map((day) => ({
          Date: day,
          Title: e.title,
          Type: e.category,
          Office: e.office || "All offices",
          Repeats: e.annual ? "Yearly" : "Once",
        }));
    })
    .sort((a, b) => a.Date.localeCompare(b.Date));
  const report: Row[] =
    tab === "Calendar"
      ? calendar
      : tab === "Roster"
        ? data.roster.map((r: Row) => ({
            Employee: r.name,
            Start: stamp(r.starts, r.zone),
            End: stamp(r.ends, r.zone),
            Zone: r.zone,
            Shift: r.flexible ? "Flexible" : "Fixed",
            Grace: r.grace + " min",
            Break: r.break_min + " min",
            Revision: r.revision,
          }))
        : tab === "Sessions"
          ? data.sessions.map((r: Row) => ({
              Employee: r.name,
              Day: r.work_day,
              Mode: r.mode_name,
              Start: stamp(r.started, r.zone),
              End: stamp(r.finished, r.zone),
              Zone: r.zone,
              Break: duration(Math.floor(r.break_ms / 60000)),
            }))
          : data.days.map((r: Row) => ({
              Employee: r.name,
              Day: r.work_day,
              In: r.arrival.slice(11, 16),
              Out: r.departure
                ? r.departure.slice(11, 16) +
                  (r.departure.slice(0, 10) !== r.work_day ? " +1" : "")
                : "Open",
              Worked: duration(
                r.minutes_worked ??
                  (r.departure
                    ? Math.floor(
                        (Date.parse(r.departure + "Z") -
                          Date.parse(r.arrival + "Z")) /
                          60000,
                      )
                    : null),
              ),
              Credit: r.day_credit || "Legacy",
              Late: duration(r.late_min),
              Early: duration(r.early_min),
              Overtime: duration(r.extra_min),
              Zone: r.zone || "Asia/Kolkata",
            }));
  const rows = report.filter((r) =>
    Object.values(r)
      .join(" ")
      .toLowerCase()
      .includes(search.trim().toLowerCase()),
  );
  return (
    <div className="timeOffice">
      <section className="clockCard">
        <div>
          <h2>
            <Clock3 size={20} />
            {current
              ? current.paused
                ? "On break"
                : "Checked in"
              : "Ready to check in"}
          </h2>
          <p>
            {current
              ? "Since " +
                current.work_day +
                " · " +
                current.arrival.slice(11, 16)
              : data.today}{" "}
            · {data.zone}
          </p>
        </div>
        <div className="flowActions">
          {current ? (
            <>
              {current.paused ? (
                <button
                  className="primary"
                  disabled={busy}
                  onClick={() => send("resume")}
                >
                  End break
                </button>
              ) : (
                <>
                  <button disabled={busy} onClick={() => send("pause")}>
                    Start break
                  </button>
                  <button
                    disabled={busy}
                    className="primary"
                    onClick={() => send("check-out")}
                  >
                    Check out
                  </button>
                </>
              )}
            </>
          ) : (
            <>
              <select
                aria-label="Work location"
                value={remote ? "Remote" : "Office"}
                onChange={(e) => mode(e.target.value === "Remote")}
              >
                <option>Office</option>
                <option>Remote</option>
              </select>
              <button
                className="primary"
                disabled={busy}
                onClick={() => send("check-in", { remote })}
              >
                Check in
              </button>
            </>
          )}
        </div>
      </section>
      <div className="tabs">
        {[
          "Daily report",
          "Sessions",
          "Roster",
          "Calendar",
          "Requests",
          ...(admin ? ["Cutoff"] : []),
        ].map((t) => (
          <button
            key={t}
            aria-pressed={tab === t}
            onClick={() => {
              select(t);
              filter("");
              more(20);
              notify("");
            }}
          >
            {t}
          </button>
        ))}
      </div>
      <div className="flowActions">
        <label>
          From{" "}
          <input
            aria-label="From date"
            type="date"
            disabled={busy}
            value={data.from}
            onChange={async (e) => {
              if (e.target.value) {
                wait(true);
                await load(e.target.value).catch((e) => notify(e.message));
                wait(false);
              }
            }}
          />
        </label>{" "}
        through {data.until}
        <button
          aria-label="Refresh time"
          onClick={() =>
            load(data.from)
              .then(() => notify("Updated"))
              .catch((e) => notify(e.message))
          }
        >
          <RefreshCw size={16} />
        </button>
        <span role="status">{message}</span>
      </div>
      {tab === "Calendar" && staff && (
        <section>
          <details>
            <summary>New calendar date</summary>
            <form className="flowStack" onSubmit={form("events")}>
              <div className="timeFields">
                <label>
                  Title
                  <input required name="title" maxLength={100} />
                </label>
                <label>
                  Date
                  <input required name="day" type="date" />
                </label>
                <label>
                  Category
                  <select name="category">
                    {["Holiday", "Event", "Optional", "Restricted"].map((c) => (
                      <option key={c}>{c}</option>
                    ))}
                  </select>
                </label>
                <label>
                  Office
                  <select name="office">
                    <option value="">All offices</option>
                    {d.catalog
                      .filter((i: Row) => i.kind === "Office")
                      .map((i: Row) => (
                        <option key={i.id}>{i.name}</option>
                      ))}
                  </select>
                </label>
              </div>
              <label className="choice">
                <input type="checkbox" name="annual" />
                Repeat annually
              </label>
              <button className="primary" disabled={busy}>
                Publish date
              </button>
            </form>
          </details>
        </section>
      )}
      {tab === "Roster" && staff && (
        <section>
          <details>
            <summary>Assign shifts</summary>
            <form className="flowStack" onSubmit={form("roster")}>
              <label>
                Employees · select one or more
                <select multiple required name="employees">
                  {d.employees
                    .filter((i: Row) => i.active)
                    .map((i: Row) => (
                      <option key={i.id} value={i.id}>
                        {i.name} · {i.employee_code || i.id}
                      </option>
                    ))}
                </select>
              </label>
              <div className="timeFields">
                {["from", "through"].map((k) => (
                  <label key={k}>
                    {k === "from" ? "First day" : "Last day"}
                    <input type="date" required name={k} />
                  </label>
                ))}
                <label>
                  Start
                  <input
                    name="start"
                    type="time"
                    defaultValue="09:00"
                    required
                  />
                </label>
                <label>
                  End
                  <input name="end" type="time" defaultValue="18:00" required />
                </label>
                <label>
                  Grace in minutes
                  <input
                    required
                    type="number"
                    min="0"
                    max="180"
                    defaultValue="10"
                    name="grace"
                  />
                </label>
                <label>
                  Planned break in minutes
                  <input
                    required
                    type="number"
                    min="0"
                    max="360"
                    defaultValue="60"
                    name="rest"
                  />
                </label>
              </div>
              <label className="choice">
                <input name="flexible" type="checkbox" />
                Flexible arrival and departure
              </label>
              <label className="choice">
                <input name="includeOff" type="checkbox" />
                Include holidays and weekly days off
              </label>
              <p>
                Up to 31 days in {data.zone}. An earlier end time means the next
                morning.
              </p>
              <button className="primary" disabled={busy}>
                Publish roster
              </button>
            </form>
          </details>
        </section>
      )}
      {tab === "Requests" ? (
        <>
          <section>
            <h2>Request a change</h2>
            <form className="flowStack" onSubmit={form("requests")}>
              <div className="timeFields">
                <label>
                  Request type
                  <select
                    value={category}
                    onChange={(e) => choose(e.target.value)}
                  >
                    <option value="Manual">Missing session</option>
                    {current && (
                      <option value="Checkout">Missed checkout</option>
                    )}
                    <option value="Shift">Change shift</option>
                  </select>
                </label>
                {category !== "Checkout" && (
                  <label>
                    Start
                    <input type="datetime-local" required name="start" />
                  </label>
                )}
                <label>
                  End
                  <input type="datetime-local" required name="end" />
                </label>
                <label>
                  Reason
                  <input required name="reason" maxLength={300} />
                </label>
              </div>
              <button className="primary" disabled={busy}>
                Send for review
              </button>
            </form>
          </section>
          {data.requests.length === 0 && <p>No requests in this period.</p>}
          {data.requests.map((r: Row) => (
            <section key={r.id}>
              <h2>
                {r.name} · {r.category} · {r.state}
              </h2>
              <p>
                {stamp(r.starts, r.zone)} – {stamp(r.ends, r.zone)} · {r.zone}
              </p>
              <p>{r.reason}</p>
              {r.employee !== d.me.id && r.state === "Pending" && (
                <div className="flowActions">
                  {["Approve", "Reject"].map((a) => (
                    <button
                      key={a}
                      disabled={busy}
                      onClick={() =>
                        send("requests/" + r.id + "/" + a.toLowerCase())
                      }
                    >
                      {a}
                    </button>
                  ))}
                </div>
              )}
            </section>
          ))}
        </>
      ) : tab === "Cutoff" ? (
        <section>
          <h2>
            {data.cutoff ? "Closed through " + data.cutoff : "All periods open"}
          </h2>
          <form className="flowStack" onSubmit={form("close")}>
            <label>
              Close through
              <input type="date" required name="through" />
            </label>
            <label className="choice">
              <input required type="checkbox" />I understand that closing these
              days permanently blocks attendance changes.
            </label>
            <button className="primary" disabled={busy}>
              Close period
            </button>
          </form>
        </section>
      ) : (
        <section className="list">
          <div className="tools">
            <input
              placeholder="Search records"
              aria-label="Search attendance"
              value={search}
              onChange={(e) => filter(e.target.value)}
            />
            <button disabled={!rows.length} onClick={() => save(rows, tab)}>
              <Download size={16} />
              Export CSV
            </button>
          </div>
          {rows.length ? (
            <div className="scroll">
              <table>
                <thead>
                  <tr>
                    {Object.keys(rows[0]).map((k) => (
                      <th key={k}>{k}</th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {rows.slice(0, limit).map((r, i) => (
                    <tr key={i}>
                      {Object.entries(r).map(([k, v]) => (
                        <td key={k}>{v}</td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <p className="tools">No matching records in this period.</p>
          )}
          {rows.length > limit && (
            <button className="tools" onClick={() => more(limit + 30)}>
              Show more · {rows.length - limit} remaining
            </button>
          )}
        </section>
      )}
    </div>
  );
}
