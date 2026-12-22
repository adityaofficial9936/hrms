import { useEffect, useState, type ReactNode } from "react";
import { Download, Printer, RefreshCw } from "lucide-react";
type Row = Record<string, any>;
type Props = {
  api: (path: string, body?: Row) => Promise<any>;
  open: (m: { title: string; body: ReactNode }) => void;
  departments: Row[];
};
const period = (r: Row) =>
  [
    r.start || r.period_start,
    "–",
    r.end || r.period_end,
    "·",
    r.department || "All departments",
    "·",
    r.office || "All offices",
  ].join(" ");
function value(line?: Row) {
  if (line?.value == null) return "—";
  const n = line.value.toLocaleString(undefined, { maximumFractionDigits: 2 });
  return line.unit === "%"
    ? n + "%"
    : line.unit === "count"
      ? n
      : n + " " + line.unit;
}
function Lines({ lines }: { lines: Row[] }) {
  return (
    <div className="scroll">
      <table>
        <thead>
          <tr>
            <th>Section</th>
            <th>Metric</th>
            <th>Group</th>
            <th>Result</th>
          </tr>
        </thead>
        <tbody>
          {lines.map((r, i) => (
            <tr key={i}>
              <td>{r.section}</td>
              <td>{r.metric}</td>
              <td>{r.label || "—"}</td>
              <td>{value(r)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
function Chart({ title, rows }: { title: string; rows: Row[] }) {
  const max = Math.max(1, ...rows.map((r) => r.value));
  return (
    <section>
      <h2>{title}</h2>
      {!rows.length && <p>No matching records.</p>}
      {rows.map((r) => (
        <div className="reportBar" key={r.label}>
          <span>{r.label}</span>
          <div aria-hidden>
            <i style={{ width: (100 * r.value) / max + "%" }} />
          </div>
          <b>{r.value}</b>
        </div>
      ))}
    </section>
  );
}
export function Analytics({ api, departments, open }: Props) {
  const [b, set] = useState<Row>(),
    [report, display] = useState<Row>(),
    [tab, select] = useState("Analytics"),
    [busy, wait] = useState(false),
    [msg, say] = useState(""),
    [section, group] = useState("All");
  async function load() {
    set(await api("analytics"));
  }
  async function run(action: () => Promise<void>) {
    if (busy) return;
    wait(true);
    say("");
    try {
      await action();
    } catch (e: any) {
      say(e.message);
      display(undefined);
    } finally {
      wait(false);
    }
  }
  useEffect(() => {
    run(load);
  }, []);
  async function save(format: string) {
    if (!report) return;
    const blob: Blob = await api("analytics/" + report.id + "/download", {
      format,
    });
    if (format === "PRINT") {
      const s = JSON.parse(await blob.text());
      open({
        title: "Company analytics",
        body: (
          <div className="reportPrint">
            <p>{period(s.filter)}</p>
            <p>
              Captured {new Date(s.created).toLocaleString()} · {s.lines.length}{" "}
              metrics
            </p>
            <button className="primary" onClick={() => window.print()}>
              Print or save PDF
            </button>
            <Lines lines={s.lines} />
          </div>
        ),
      });
      return;
    }
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = "analytics-" + report.id + "." + format.toLowerCase();
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 30000);
  }
  const lines: Row[] = report?.lines || [];
  const entries =
    section === "All" ? lines : lines.filter((r) => r.section === section);
  return (
    <div className="timeOffice development analytics">
      <div className="row">
        <div className="tabs">
          {["Analytics", "Saved reports"].map((t) => (
            <button
              key={t}
              disabled={busy}
              aria-pressed={tab === t}
              onClick={() => select(t)}
            >
              {t}
            </button>
          ))}
        </div>
        <div className="flowActions">
          <span role="status">{busy ? "Working…" : msg}</span>
          <button className="text" disabled={busy} onClick={() => run(load)}>
            <RefreshCw size={15} />
            Refresh list
          </button>
        </div>
      </div>
      {b && tab === "Analytics" && (
        <>
          <section>
            <h2>Company analytics</h2>
            <p>
              Choose up to 366 days in {b.zone}. Saved reports expire after
              seven days.
            </p>
            <form
              className="flowStack"
              onSubmit={(e) => {
                e.preventDefault();
                const data: Row = Object.fromEntries(
                  new FormData(e.currentTarget),
                );
                run(async () => {
                  const result = await api("analytics", {
                    ...data,
                    department: data.department || null,
                    office: data.office || null,
                  });
                  display(result);
                  group("All");
                  await load();
                });
              }}
            >
              <div className="timeFields">
                <label>
                  From
                  <input
                    name="start"
                    type="date"
                    required
                    max={b.today}
                    defaultValue={b.today.slice(0, 8) + "01"}
                  />
                </label>
                <label>
                  Through
                  <input
                    name="end"
                    type="date"
                    required
                    max={b.today}
                    defaultValue={b.today}
                  />
                </label>
                <label>
                  Department
                  <select name="department">
                    <option value="">All departments</option>
                    {departments.map((r) => (
                      <option key={r.name}>{r.name}</option>
                    ))}
                  </select>
                </label>
                <label>
                  Office
                  <select name="office">
                    <option value="">All offices</option>
                    {b.offices.map((v: string) => (
                      <option key={v}>{v}</option>
                    ))}
                  </select>
                </label>
              </div>
              <button className="primary" disabled={busy}>
                Generate report
              </button>
            </form>
          </section>
          {report && (
            <>
              <section>
                <div className="row">
                  <h2>{period(report.filter)}</h2>
                  <b>{lines.length} metrics</b>
                </div>
                <p>
                  Captured {new Date(report.created).toLocaleString()} · Expires{" "}
                  {new Date(report.expires).toLocaleString()}
                </p>
                {b.admin && (
                  <div className="flowActions">
                    {["CSV", "XLSX", "PRINT"].map((format) => (
                      <button
                        className="text"
                        key={format}
                        disabled={busy}
                        onClick={() => run(() => save(format))}
                      >
                        {format === "PRINT" ? (
                          <Printer size={16} />
                        ) : (
                          <Download size={16} />
                        )}
                        {format === "PRINT"
                          ? "Print / PDF"
                          : "Download " + format}
                      </button>
                    ))}
                  </div>
                )}
              </section>
              <section>
                <details>
                  <summary>Report summary</summary>
                  <p>
                    For {period(report.filter)}, closing headcount was{" "}
                    {value(lines.find((r) => r.metric === "Closing headcount"))}{" "}
                    with {value(lines.find((r) => r.metric === "Departures"))}{" "}
                    recorded departures. Rostered days without an attendance
                    record totaled{" "}
                    {value(
                      lines.find((r) => r.metric === "Missing attendance"),
                    )}
                    . Approved project time totaled{" "}
                    {value(
                      lines.find((r) => r.metric === "Approved project time"),
                    )}
                    .
                  </p>
                  <p>
                    This summary uses the displayed snapshot. Check missing
                    attendance against leave records before drawing conclusions.
                  </p>
                </details>
              </section>
              <div className="leaveCards">
                {[
                  "Closing headcount",
                  "Retention",
                  "Attendance",
                  "Billable utilization",
                ].map((k) => (
                  <section key={k}>
                    <p>{k}</p>
                    <strong>{value(lines.find((r) => r.metric === k))}</strong>
                  </section>
                ))}
              </div>
              <div className="portalGrid">
                <Chart
                  title="People by department"
                  rows={lines.filter((r) => r.metric === "Department")}
                />
                <Chart
                  title="Departures by month"
                  rows={lines.filter((r) => r.metric === "Attrition")}
                />
              </div>
              <section>
                <div className="row">
                  <h2>Metric details</h2>
                  <label>
                    Section
                    <select
                      value={section}
                      onChange={(e) => group(e.target.value)}
                    >
                      {["All", ...new Set(lines.map((r) => r.section))].map(
                        (t) => (
                          <option key={t}>{t}</option>
                        ),
                      )}
                    </select>
                  </label>
                </div>
                <p>
                  Showing {entries.length} of {lines.length}. Downloads include
                  the whole report. A dash means no denominator or no dated
                  hires.
                </p>
                <Lines lines={entries} />
                <details>
                  <summary>How to read the numbers</summary>
                  <p>
                    Employment uses current assignments and recorded exits.
                    Turnover divides departures by average opening and closing
                    headcount. Retention follows the opening group. Missing
                    attendance counts rostered days without a record, including
                    possible leave.
                  </p>
                  <p>
                    Leave uses start dates. Training uses due dates. Claims use
                    expense dates and current payment status. Utilization is the
                    billable share of approved project minutes.
                  </p>
                  <p>
                    {report.filter.office
                      ? "Hiring is excluded because job locations do not map to offices."
                      : "Hiring uses dated applications received in the period and current outcomes."}{" "}
                    {b.admin &&
                      "Simulated gross includes the whole payroll months touched by the filter."}
                  </p>
                </details>
              </section>
            </>
          )}
        </>
      )}
      {b && tab === "Saved reports" && (
        <section>
          <h2>Your saved reports</h2>
          <p>
            The 30 most recent available reports are shown. Only you can reopen
            them.
          </p>
          {b.admin && (
            <div className="payEntry">
              <b>Daily in-app delivery</b>
              <p>
                Receive yesterday’s company-wide report here each morning,
                starting tomorrow.
              </p>
              <button
                disabled={busy}
                className="primary"
                onClick={() =>
                  run(async () => {
                    await api("analytics/schedule", { enabled: !b.scheduled });
                    await load();
                  })
                }
              >
                {b.scheduled ? "Stop daily reports" : "Enable daily reports"}
              </button>
            </div>
          )}
          {!b.history.length && <p>No saved reports.</p>}
          {b.history.map((r: Row) => (
            <div key={r.id} className="payEntry row">
              <div>
                <b>{period(r)}</b>
                <p>
                  {r.delivery_day ? "Daily" : "On demand"} ·{" "}
                  {new Date(r.created).toLocaleString()}
                </p>
              </div>
              <button
                className="text"
                disabled={busy}
                onClick={() =>
                  run(async () => {
                    display(await api("analytics/" + r.id));
                    group("All");
                    select("Analytics");
                  })
                }
              >
                Open report
              </button>
            </div>
          ))}
        </section>
      )}
    </div>
  );
}
