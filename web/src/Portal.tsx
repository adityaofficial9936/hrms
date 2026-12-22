import { useEffect, useState, type ReactNode } from "react";
import { ArrowUpRight, LockKeyhole, RefreshCw } from "lucide-react";
type Row = Record<string, any>;
type Props = {
  base: string;
  me: Row;
  api: (path: string, body?: Row) => Promise<any>;
  go: (page: string) => void;
  profile: () => void;
};
const links: Record<string, string> = {
  attendance: "Attendance",
  leaves: "Leave requests",
  expenses: "Expenses",
  projects: "Project time",
  reviews: "Performance",
  learning: "Learning",
  assets: "Assets",
  documents: "Documents",
  payroll: "Payslips",
  helpdesk: "Contact HR",
  approvals: "Approvals",
  community: "Community",
};
const tabs: Record<string, string[]> = {
  "self-service": ["Overview", "Directory"],
  team: ["Overview", "Leave calendar"],
  helpdesk: ["Requests", "New request", "Activity"],
  community: ["News", "Events", "Recognition", "Surveys", "Knowledge"],
};
function options(values: string[]) {
  return values.map((v) => <option key={v}>{v}</option>);
}
function text(label: string, name: string, length = 120) {
  return (
    <label>
      {label}
      <input name={name} maxLength={length} required />
    </label>
  );
}
function area(label: string, name: string) {
  return (
    <label>
      {label}
      <textarea required rows={4} name={name} maxLength={2000} />
    </label>
  );
}
function metrics(values: Row) {
  return (
    <div className="leaveCards">
      {Object.entries(values).map(([k, v]) => (
        <section key={k}>
          <p>{k}</p>
          <strong>{v}</strong>
        </section>
      ))}
    </div>
  );
}
const stamp = (value: string) => new Date(value).toLocaleString();
const empty = <p>No records to display.</p>;
function BoardPost({ post: r }: { post: Row }) {
  return (
    <div className="payEntry">
      <div className="row">
        <h3>{r.title}</h3>
        {r.event_day && <b>{r.event_day}</b>}
      </div>
      <p className="portalBody">{r.body}</p>
      <small>
        {r.recipient && "For " + r.recipient + " · "}
        {r.author} · {stamp(r.created)}
      </small>
    </div>
  );
}
export function Portal({ base, me, api, go, profile }: Props) {
  const [b, set] = useState<Row>(),
    [tab, show] = useState(tabs[base][0]),
    [busy, wait] = useState(false),
    [status, say] = useState(""),
    [search, find] = useState(""),
    [category, choose] = useState("General");
  async function load() {
    set(await api(base));
  }
  useEffect(() => {
    load().catch((e) => say(e.message));
  }, []);
  function select(t: string) {
    show(t);
    find("");
    say("");
    choose("General");
  }
  function form(
    path: string,
    button: string,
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
          if (body.attachment === "") delete body.attachment;
          if (!path.endsWith("/vote") && !path.endsWith("/close"))
            body.id = f.dataset.retry ||= crypto.randomUUID();
          wait(true);
          say("");
          try {
            await api(base + path, body);
            delete f.dataset.retry;
            f.reset();
            if (path === "") select("Requests");
            say("Saved");
            try {
              await load();
            } catch {
              set(undefined);
              say("Saved. Refresh to see changes.");
            }
          } catch (e: any) {
            say(e.message);
          } finally {
            wait(false);
          }
        }}
      >
        {children}
        <button disabled={busy} className="primary">
          {button}
        </button>
      </form>
    );
  }
  const shortcuts = (keys: string[]) => (
    <section>
      <h2>Quick links</h2>
      <div className="portalLinks">
        {keys.map((k) => (
          <button key={k} onClick={() => go(k)}>
            {links[k]}
            <ArrowUpRight size={16} />
          </button>
        ))}
      </div>
    </section>
  );
  const header = (
    <div className="row">
      <div className="tabs">
        {tabs[base].map((t) => (
          <button key={t} aria-pressed={tab === t} onClick={() => select(t)}>
            {t}
          </button>
        ))}
      </div>
      <div className="flowActions">
        <span role="status">{status || (!b ? "Loading…" : "")}</span>
        <button
          disabled={busy}
          className="text"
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
  );
  let body: ReactNode;
  if (!b) body = null;
  else if (base === "self-service") {
    const list = b.directory.filter((e: Row) =>
      [e.name, e.department, e.title]
        .join(" ")
        .toLowerCase()
        .includes(search.trim().toLowerCase()),
    );
    body =
      tab === "Directory" ? (
        <section>
          <h2>Company directory</h2>
          <label>
            Find a colleague
            <input
              type="search"
              value={search}
              onChange={(e) => find(e.target.value)}
              placeholder="Name, title or department"
            />
          </label>
          {!list.length && empty}
          {list.map((r: Row) => (
            <div key={r.id} className="payEntry">
              <b>{r.name}</b>
              <p>
                {r.title} · {r.department}
              </p>
            </div>
          ))}
        </section>
      ) : (
        <>
          <section className="clockCard">
            <div>
              <h2>{me.name}</h2>
              <p>
                {me.title} · {me.department}
              </p>
            </div>
            <button className="primary" onClick={profile}>
              View profile
            </button>
          </section>
          {metrics({
            "Upcoming leave": b.leave.length,
            "Assigned assets": b.assets,
            "Open courses": b.training,
          })}
          {shortcuts([
            "attendance",
            "leaves",
            "payroll",
            "expenses",
            "projects",
            "assets",
            "learning",
            "reviews",
            "documents",
            "helpdesk",
            "community",
            "approvals",
          ])}
          <div className="portalGrid">
            <section>
              <h2>Recent attendance</h2>
              {!b.attendance.length && empty}
              {b.attendance.map((a: Row) => (
                <p key={a.work_day}>
                  {a.work_day} · {a.departure ? "Checked out" : "Checked in"}
                </p>
              ))}
            </section>
            <section>
              <h2>Leave requests</h2>
              {!b.leave.length && empty}
              {b.leave.map((r: Row, i: number) => (
                <p key={i}>
                  {r.starts} – {r.ends} · {r.status}
                </p>
              ))}
            </section>
          </div>
          <section>
            <h2>Company updates</h2>
            {!b.notices.length && empty}
            {b.notices.map((r: Row, i: number) => (
              <BoardPost key={i} post={r} />
            ))}
          </section>
        </>
      );
  } else if (base === "team") {
    const sum = (key: string) =>
      b.members.reduce((s: number, e: Row) => s + Number(e[key]), 0);
    body =
      tab === "Overview" ? (
        <>
          {metrics({
            "Direct reports": b.members.length,
            "Checked in today": b.members.filter((e: Row) => e.arrival).length,
            "Time entries to review": sum("timesheets"),
            "Claims to review": sum("expenses"),
          })}
          <section>
            <h2>Direct reports · {b.today}</h2>
            <p>Active employees assigned to you in your department.</p>
            {!b.members.length && empty}
            {b.members.map((e: Row) => (
              <div key={e.id} className="payEntry">
                <div className="row">
                  <b>{e.name}</b>
                  <span>
                    {e.departure
                      ? "Checked out"
                      : e.arrival
                        ? "Checked in"
                        : "No check-in"}
                  </span>
                </div>
                <p>
                  {e.title} · {e.timesheets} time entries · {e.expenses} claims
                  awaiting review
                </p>
              </div>
            ))}
          </section>
          {shortcuts([
            "leaves",
            "attendance",
            "projects",
            "expenses",
            "reviews",
            "approvals",
            "helpdesk",
          ])}
        </>
      ) : (
        <section>
          <h2>Upcoming team leave</h2>
          {!b.leave.length && empty}
          {b.leave.map((r: Row, i: number) => (
            <div key={i} className="payEntry">
              <b>
                {r.name} · {r.status}
              </b>
              <p>
                {r.starts} – {r.ends}
              </p>
            </div>
          ))}
        </section>
      );
  } else if (base === "helpdesk") {
    const active = b.cases.filter((r: Row) => !r.resolved);
    const overdue = (c: Row) => !c.resolved && Date.parse(c.due) < Date.now();
    const rated = b.cases.filter((c: Row) => c.rating);
    const notice = (
      <section className="clockCard">
        <div>
          <h2>
            <LockKeyhole size={19} />
            Private requests
          </h2>
          <p>
            Only you and the HR officer you select can see your request. Your
            name is shown. Escalation alerts the same officer.
          </p>
        </div>
      </section>
    );
    if (tab === "New request")
      body = (
        <>
          {notice}
          <section>
            <h2>Contact HR</h2>
            {!b.officers.length ? (
              <p>
                No other active HR officer is available. Ask your administrator
                to assign an HR officer before submitting.
              </p>
            ) : (
              form(
                "",
                "Send request",
                <>
                  <div className="timeFields">
                    <label>
                      HR officer
                      <select required name="officer" defaultValue="">
                        <option value="">Choose an officer</option>
                        {b.officers.map((e: Row) => (
                          <option key={e.id} value={e.id}>
                            {e.name} · {e.department} · #{e.id}
                          </option>
                        ))}
                      </select>
                    </label>
                    <label>
                      Category
                      <select
                        name="category"
                        value={category}
                        onChange={(e) => choose(e.target.value)}
                      >
                        {options([
                          "General",
                          "Benefits",
                          "Leave",
                          "Payroll",
                          "Documents",
                          "Hiring",
                          "Transfer",
                          "Grievance",
                        ])}
                      </select>
                    </label>
                    <label>
                      Priority
                      <select name="priority">
                        <option value="Normal">Normal · 72 hours</option>
                        <option value="High">High · 24 hours</option>
                        <option value="Urgent">Urgent · 4 hours</option>
                      </select>
                    </label>
                  </div>
                  {text("Subject", "subject")}
                  {area("How can HR help?", "message")}
                  {category !== "Grievance" && b.documents.length > 0 && (
                    <label>
                      Approved personal file (optional)
                      <select name="attachment">
                        <option value="">No attachment</option>
                        {b.documents.map((r: Row) => (
                          <option key={r.id} value={r.id}>
                            {r.title} · v{r.revision}
                          </option>
                        ))}
                      </select>
                      Existing document permissions still apply to the original
                      file.
                    </label>
                  )}
                </>,
              )
            )}
          </section>
        </>
      );
    else if (tab === "Activity")
      body = (
        <>
          {metrics({
            Open: active.length,
            Overdue: active.filter(overdue).length,
            Resolved: b.cases.length - active.length,
            Satisfaction: rated.length
              ? (
                  rated.reduce((s: number, r: Row) => s + r.rating, 0) /
                  rated.length
                ).toFixed(1) + " / 5"
              : "—",
          })}
          <section>
            <h2>Service targets</h2>
            <p>
              Only requests you reported or handle are counted. Deadlines use
              elapsed hours from submission.
            </p>
          </section>
        </>
      );
    else
      body = (
        <>
          {notice}
          {!b.cases.length && (
            <section>
              <h2>No requests yet</h2>
              <p>Choose New request to contact HR.</p>
            </section>
          )}
          {b.cases.map((r: Row) => {
            const staff = r.officer === me.id;
            const act = (
              action: string,
              label: string,
              fields: ReactNode = area("Message", "message"),
            ) =>
              form("/" + r.id, label, fields, { action, revision: r.revision });
            return (
              <section key={r.id + r.revision}>
                <div className="row">
                  <h2>{r.subject}</h2>
                  <b>
                    {r.resolved
                      ? "Resolved"
                      : overdue(r)
                        ? "Overdue"
                        : r.escalated
                          ? "Escalated"
                          : "Open"}
                  </b>
                </div>
                <p>
                  {r.category} · {r.priority} ·{" "}
                  {staff ? "From " + r.requester : "With " + r.handler}
                </p>
                <p>
                  {r.resolved
                    ? "Resolved " + stamp(r.resolved)
                    : "Due " + stamp(r.due)}
                  {r.escalated ? " · Escalated" : ""}
                </p>
                {r.attachment && (
                  <button
                    className="text"
                    onClick={async () => {
                      try {
                        const link = document.createElement("a");
                        link.href = URL.createObjectURL(
                          await api(
                            "documents/" + r.attachment + "/download",
                            {},
                          ),
                        );
                        link.download = "attachment";
                        link.click();
                        setTimeout(() => URL.revokeObjectURL(link.href), 30000);
                      } catch (e: any) {
                        say(e.message);
                      }
                    }}
                  >
                    Download attachment
                  </button>
                )}
                <details>
                  <summary>Conversation</summary>
                  {b.messages
                    .filter((m: Row) => m.ticket === r.id)
                    .map((m: Row) => (
                      <div key={m.id} className="payEntry">
                        <b>
                          {m.kind === "Internal" ? "Internal note · " : ""}
                          {m.name}
                        </b>
                        <small> · {stamp(m.created)}</small>
                        <p className="portalBody">{m.message}</p>
                      </div>
                    ))}
                  {!r.resolved && (
                    <>
                      {act("Reply", "Send reply")}
                      {staff ? (
                        <>
                          <details>
                            <summary>Internal note</summary>
                            {act(
                              "Internal",
                              "Save private note",
                              area("Only visible to you", "message"),
                            )}
                          </details>
                          <details>
                            <summary>Resolve request</summary>
                            {act(
                              "Resolve",
                              "Confirm resolution",
                              area("Resolution for reporter", "message"),
                            )}
                          </details>
                        </>
                      ) : (
                        !r.escalated && (
                          <details>
                            <summary>Escalate request</summary>
                            {act(
                              "Escalate",
                              "Alert officer",
                              area("Reason", "message"),
                            )}
                          </details>
                        )
                      )}
                    </>
                  )}
                </details>
                {r.rating ? (
                  <p>Satisfaction · {r.rating} / 5</p>
                ) : (
                  r.resolved &&
                  !staff &&
                  act(
                    "Rate",
                    "Send rating",
                    <label>
                      Satisfaction out of 5
                      <select required defaultValue="" name="rating">
                        <option value="">Select a rating</option>
                        {options(["1", "2", "3", "4", "5"])}
                      </select>
                    </label>,
                  )
                )}
              </section>
            );
          })}
        </>
      );
  } else if (tab === "Surveys") {
    body = (
      <>
        <section>
          <h2>Polls and pulse surveys</h2>
          <p>
            Participation is recorded separately from answer totals. Results
            appear only after closure with at least {b.minimum} responses.
          </p>
          {b.publish && (
            <details>
              <summary>New question</summary>
              {form(
                "/polls",
                "Publish question",
                <>
                  <label>
                    Format
                    <select name="kind">{options(["Survey", "Poll"])}</select>
                  </label>
                  {text("Question", "question", 240)}
                </>,
              )}
            </details>
          )}
        </section>
        {b.polls.map((q: Row) => {
          const path = "/polls/" + q.id,
            r = q.results,
            labels =
              q.kind === "Poll"
                ? ["Yes", "Unsure", "No"]
                : ["Agree", "Neutral", "Disagree"];
          return (
            <section key={q.id}>
              <div className="row">
                <h2>{q.question}</h2>
                <b>{q.closed ? "Closed" : q.answered ? "Answered" : "Open"}</b>
              </div>
              {q.closed ? (
                r ? (
                  <div className="portalLinks">
                    {["positive", "neutral", "negative"].map((k, i) => (
                      <div key={k}>
                        {labels[i]} · <b>{r[k]}</b>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p>Results withheld to protect privacy.</p>
                )
              ) : (
                <>
                  {!q.answered &&
                    form(
                      path + "/vote",
                      "Submit response",
                      <label>
                        Your answer
                        <select name="choice" required defaultValue="">
                          <option value="">Choose…</option>
                          {["Positive", "Neutral", "Negative"].map((v, i) => (
                            <option value={v} key={v}>
                              {labels[i]}
                            </option>
                          ))}
                        </select>
                      </label>,
                    )}
                  {b.publish && q.author === me.id && (
                    <details>
                      <summary>Close voting</summary>
                      <p>
                        Closing is permanent. Small groups will have no visible
                        results.
                      </p>
                      {form(path + "/close", "Confirm closure")}
                    </details>
                  )}
                </>
              )}
            </section>
          );
        })}
      </>
    );
  } else {
    const kind: Record<string, string> = {
      News: "Announcement",
      Events: "Event",
      Knowledge: "Guide",
      Recognition: "Recognition",
    };
    const list = b.posts.filter(
      (r: Row) =>
        r.kind === kind[tab] &&
        [r.title, r.body]
          .join(" ")
          .toLowerCase()
          .includes(search.toLowerCase()),
    );
    body = (
      <section>
        <h2>
          {tab === "News"
            ? "Company announcements"
            : tab === "Knowledge"
              ? "Knowledge base"
              : tab}
        </h2>
        {(b.publish || tab === "Recognition") && (
          <details>
            <summary>
              {tab === "Recognition"
                ? "Recognize a colleague"
                : "New " + kind[tab].toLowerCase()}
            </summary>
            <p>Visible to everyone in your company.</p>
            {form(
              "/posts",
              "Publish",
              <>
                {tab === "Recognition" && (
                  <label>
                    Colleague
                    <select name="recipient" defaultValue="" required>
                      <option value="">Choose…</option>
                      {b.directory
                        .filter((e: Row) => e.id !== me.id)
                        .map((e: Row) => (
                          <option value={e.id} key={e.id}>
                            {e.name} · {e.department}
                          </option>
                        ))}
                    </select>
                  </label>
                )}
                {tab === "Events" && (
                  <label>
                    Event date
                    <input name="eventDay" min={b.today} required type="date" />
                  </label>
                )}
                {text("Title", "title")}
                {area("Message", "body")}
              </>,
              { kind: kind[tab] },
            )}
          </details>
        )}
        {tab === "Knowledge" && (
          <label>
            Search guides
            <input
              type="search"
              value={search}
              onChange={(e) => find(e.target.value)}
            />
          </label>
        )}
        {!list.length && empty}
        {list.map((r: Row) => (
          <BoardPost key={r.id} post={r} />
        ))}
      </section>
    );
  }
  return (
    <div className="timeOffice development portal">
      {header}
      <div className="timeOffice" key={tab}>
        {body}
      </div>
    </div>
  );
}
