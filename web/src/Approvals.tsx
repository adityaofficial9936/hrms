import { useState, useEffect, type FormEvent } from "react";
import {
  Bell,
  Check,
  ClipboardCheck,
  GitBranch,
  Send,
  X,
  Plus,
  History,
  Clock3,
} from "lucide-react";
import { formatInstant } from "./Preferences";
type Row = Record<string, any>;
type Api = (path: string, body?: Row) => Promise<any>;
const roles: Row = {
  MANAGER: "Department manager",
  HR: "HR",
  ADMIN: "Administrator",
  RECRUITER: "Recruiter",
};
const routeLabel = (route: string) =>
  route
    .split(">")
    .map((group) =>
      group
        .split("+")
        .map((role) => roles[role])
        .join(" + "),
    )
    .join(" → ");
function Builder({ rule }: { rule: Row }) {
  const [steps, set] = useState<string[]>(
    rule.route?.split(/(?=[+>])/) || ["ADMIN"],
  );
  const change = (i: number, v: string) =>
    set(steps.map((s, n) => (n === i ? v : s)));
  return (
    <>
      <label>
        Workflow name
        <input
          required
          name="label"
          maxLength={80}
          defaultValue={rule.label}
          readOnly={!!rule.label}
        />
      </label>
      <div className="flowStack">
        <b>Review order</b>
        {steps.map((step, i) => (
          <div className="flowActions" key={i}>
            {i > 0 && (
              <select
                aria-label={"Sequence " + (i + 1)}
                value={step[0]}
                onChange={(e) => change(i, e.target.value + step.slice(1))}
              >
                <option value=">">Then</option>
                <option value="+">In parallel</option>
              </select>
            )}
            <select
              aria-label={"Reviewer " + (i + 1)}
              value={i ? step.slice(1) : step}
              onChange={(e) => change(i, (i ? step[0] : "") + e.target.value)}
            >
              {Object.entries(roles).map(([k, v]) => (
                <option
                  key={k}
                  value={k}
                  disabled={steps.some((s, n) => n !== i && s.endsWith(k))}
                >
                  {v}
                </option>
              ))}
            </select>
            {i > 0 && (
              <button
                type="button"
                aria-label="Remove reviewer"
                onClick={() => set(steps.filter((_, n) => i !== n))}
              >
                <X />
              </button>
            )}
          </div>
        ))}
        <input type="hidden" name="route" value={steps.join("")} />
        {steps.length < 4 && (
          <button
            type="button"
            className="text"
            onClick={() =>
              set([
                ...steps,
                ">" +
                  Object.keys(roles).find(
                    (k) => !steps.some((s) => s.endsWith(k)),
                  ),
              ])
            }
          >
            <Plus />
            Add reviewer
          </button>
        )}
        <small>
          Parallel reviewers must all approve before the next stage.
        </small>
      </div>
      <label>
        Hours per stage
        <input
          name="hours"
          type="number"
          required
          min="1"
          max="720"
          defaultValue={rule.hours || 24}
        />
      </label>
      {!steps.join("").includes("ADMIN") && (
        <label>
          Require final admin review at or above
          <input
            type="number"
            name="threshold"
            min="0.01"
            step="0.01"
            placeholder="Optional amount in company currency"
            defaultValue={rule.threshold}
          />
        </label>
      )}
    </>
  );
}
export function Approvals({
  api,
  me,
  zone,
  locale,
  onCount,
  start,
}: {
  api: Api;
  me: Row;
  zone: string;
  locale: string;
  onCount: (n: number) => void;
  start: string;
}) {
  const admin = me.access_role === "ADMIN";
  const [tab, select] = useState(start),
    [board, set] = useState<Row>(),
    [inbox, receive] = useState<Row>(),
    [panel, edit] = useState<Row>(),
    [error, fail] = useState(""),
    [busy, wait] = useState(false),
    [log, show] = useState<Row[]>([]),
    [delegates, options] = useState<Row[]>([]),
    [feedback, tell] = useState(""),
    [deliveries, track] = useState<Row[]>([]),
    [action, choose] = useState("Approved"),
    [generation, reload] = useState(0);
  const date = (v: string) => formatInstant(v, zone, locale);
  useEffect(() => {
    let live = true;
    async function read() {
      try {
        const [data, mail, attempts] = await Promise.all([
          api("approvals"),
          api("notifications"),
          admin && tab === "Delivery"
            ? api("notifications/deliveries")
            : Promise.resolve([]),
        ]);
        if (live) {
          set(data);
          receive(mail);
          onCount(mail.unread);
          track(attempts);
        }
      } catch (e: any) {
        if (live) fail(e.message);
      }
    }
    read();
    const timer = setInterval(() => {
      if (!document.hidden) read();
    }, 30000);
    return () => {
      live = false;
      clearInterval(timer);
    };
  }, [tab, generation]);
  function open(kind: string, r: Row = {}) {
    fail("");
    tell("");
    choose("Approved");
    options([]);
    show([]);
    edit({ kind, r, key: crypto.randomUUID() });
  }
  useEffect(() => {
    if (panel?.kind !== "Review") return;
    let live = true;
    const row = panel.r;
    Promise.all([
      api("approvals/" + row.id + "/history"),
      row.task && !row.substitute
        ? api("approvals/tasks/" + row.task + "/delegates")
        : Promise.resolve([]),
    ])
      .then(([history, choices]) => {
        if (live) {
          show(history);
          options(choices);
        }
      })
      .catch((e) => {
        if (live) fail(e.message);
      });
    return () => {
      live = false;
    };
  }, [panel]);
  async function save(path: string, body: Row, next = tab) {
    wait(true);
    fail("");
    try {
      await api(path, body);
      tell(
        path === "notifications/announce"
          ? body.at
            ? "Announcement scheduled."
            : "Announcement published."
          : "",
      );
      edit(undefined);
      select(next);
      reload((n) => n + 1);
    } catch (e: any) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f: Row = Object.fromEntries(new FormData(e.currentTarget));
    const { key, r, kind } = panel!;
    if (kind === "Publish workflow")
      return save(
        "approvals/rules",
        { ...f, threshold: f.threshold || null, version: r.version || 0 },
        "Workflows",
      );
    if (kind === "New request")
      return save("approvals", { ...f, id: key }, "My requests");
    if (kind === "Announcement")
      return save(
        "notifications/announce",
        {
          id: key,
          message: f.message,
          at: f.at ? new Date(f.at).toISOString() : null,
        },
        "Notifications",
      );
    if (kind === "Review")
      return save("approvals/" + r.id + "/tasks/" + r.task, {
        action,
        note: f.note,
        delegate: f.delegate || null,
        expires: f.expires ? new Date(f.expires).toISOString() : null,
      });
  }
  const rules: Row[] = board?.rules || [],
    requests: Row[] = board?.requests || [],
    items: Row[] = inbox?.items || [];
  const my = tab === "My requests",
    reviewed = tab === "Reviewed",
    visible = requests.filter((r) =>
      my
        ? r.owner_id === me.id
        : reviewed
          ? !r.task && r.owner_id !== me.id
          : r.task,
    );
  const r = panel?.r,
    kind = panel?.kind;
  return (
    <div className="workforce flows">
      <div className="row">
        <div>
          <h1>Approvals</h1>
          <p>Review requests, track decisions and check updates.</p>
        </div>
        {!panel && (
          <div className="flowActions">
            {admin && (
              <button className="text" onClick={() => open("Announcement")}>
                <Send />
                Announce
              </button>
            )}
            <button
              className="primary"
              disabled={!rules.length}
              onClick={() => open("New request")}
            >
              <Plus />
              New request
            </button>
          </div>
        )}
      </div>
      <div className="tabs">
        {[
          "To review",
          "My requests",
          "Reviewed",
          "Notifications",
          "Workflows",
          ...(admin ? ["Delivery"] : []),
        ].map((t) => (
          <button
            key={t}
            aria-pressed={tab === t}
            onClick={() => {
              select(t);
              edit(undefined);
              fail("");
            }}
          >
            {t}
            {t === "To review" && (
              <sup>{requests.filter((r) => r.task).length}</sup>
            )}
            {t === "Notifications" && !!inbox?.unread && (
              <sup>{inbox.unread}</sup>
            )}
          </button>
        ))}
      </div>
      {feedback && <p role="status">{feedback}</p>}
      {error && <p role="alert">{error}</p>}
      {panel ? (
        <section className="flowPanel">
          <div className="row">
            <h2>{kind === "Review" ? r.subject : kind}</h2>
            <button aria-label="Close panel" onClick={() => edit(undefined)}>
              <X />
            </button>
          </div>
          <form className="flowStack" onSubmit={submit}>
            {kind === "Publish workflow" ? (
              <Builder rule={r} />
            ) : kind === "Announcement" ? (
              <>
                <label>
                  Message for all active employees
                  <input required name="message" maxLength={500} />
                </label>
                <label>
                  Publish at (local time)
                  <input name="at" type="datetime-local" />
                </label>
                <small>Leave the time blank to publish immediately.</small>
              </>
            ) : kind === "New request" ? (
              <>
                <label>
                  Workflow
                  <select name="rule" required>
                    {rules.map((w) => (
                      <option key={w.id} value={w.id}>
                        {w.label} · {w.currency} · v{w.version}
                      </option>
                    ))}
                  </select>
                </label>
                <label>
                  Subject
                  <input required name="subject" maxLength={160} />
                </label>
                <label>
                  Amount
                  <input
                    required
                    name="amount"
                    type="number"
                    min="0"
                    step="0.01"
                    defaultValue="0"
                  />
                </label>
              </>
            ) : (
              <>
                <p>
                  {r.name} · {r.label} v{r.version} · {r.currency} {r.amount} ·{" "}
                  {r.state}
                </p>
                {r.task && (
                  <>
                    <label>
                      Decision
                      <select
                        value={action}
                        onChange={(e) => choose(e.target.value)}
                      >
                        <option value="Approved">Approve</option>
                        <option value="Rejected">Reject</option>
                        {delegates.length > 0 && (
                          <option value="Delegated">Delegate</option>
                        )}
                      </select>
                    </label>
                    {action === "Delegated" && (
                      <>
                        <label>
                          Delegate to
                          <select required name="delegate" defaultValue="">
                            <option value="" disabled>
                              Choose reviewer
                            </option>
                            {delegates.map((d) => (
                              <option key={d.id} value={d.id}>
                                {d.name} · #{d.id}
                              </option>
                            ))}
                          </select>
                        </label>
                        <small>
                          Use a colleague with the same role in the requesting
                          department.
                        </small>
                        <label>
                          Expires (local time)
                          <input
                            required
                            type="datetime-local"
                            name="expires"
                          />
                        </label>
                      </>
                    )}
                    <label>
                      Comment
                      <input
                        name="note"
                        maxLength={400}
                        required={action === "Rejected"}
                      />
                    </label>
                  </>
                )}
                {r.owner_id === me.id && r.state === "Pending" && (
                  <button
                    type="button"
                    className="text"
                    disabled={busy}
                    onClick={() => save("approvals/" + r.id + "/cancel", {})}
                  >
                    Cancel request
                  </button>
                )}
              </>
            )}
            {(kind !== "Review" || r.task) && (
              <button className="primary" disabled={busy}>
                <Check />
                {kind === "Review"
                  ? "Save decision"
                  : kind === "New request"
                    ? "Submit request"
                    : kind === "Announcement"
                      ? "Publish announcement"
                      : "Publish version"}
              </button>
            )}
          </form>
          {kind === "Review" && (
            <div className="flowStack">
              <b>Activity</b>
              {log.map((a, i) => (
                <div className="flowItem" key={i}>
                  <History />
                  <div>
                    <b>{a.action_name}</b>
                    <small>
                      {a.name || "System"} · {date(a.created)}
                    </small>
                    <p>{a.note}</p>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>
      ) : !board ? (
        <p>Loading approvals…</p>
      ) : tab === "Workflows" ? (
        <section>
          <div className="row">
            <h2>Published workflows</h2>
            {admin && (
              <button className="text" onClick={() => open("Publish workflow")}>
                <Plus />
                Create workflow
              </button>
            )}
          </div>
          {rules.map((w) => (
            <div key={w.id} className="flowItem">
              <GitBranch />
              <div>
                <b>
                  {w.label} <sup>v{w.version}</sup>
                </b>
                <p>{routeLabel(w.route)}</p>
                <small>
                  {w.hours} hours per stage
                  {w.threshold
                    ? " · Final admin review from " +
                      w.currency +
                      " " +
                      w.threshold
                    : ""}
                </small>
              </div>
              {admin && (
                <button
                  className="text"
                  onClick={() => open("Publish workflow", w)}
                >
                  Revise
                </button>
              )}
            </div>
          ))}
          {!rules.length && (
            <div className="blank">
              <GitBranch />
              No published workflows yet
            </div>
          )}
        </section>
      ) : tab === "Notifications" ? (
        <section>
          <div className="row">
            <h2>Notifications</h2>
            {inbox?.enabled && (
              <button
                className="text"
                disabled={busy}
                onClick={() =>
                  save("notifications/preferences", { email: !inbox.email })
                }
              >
                {inbox.email ? "Disable" : "Enable"} email alerts
              </button>
            )}
          </div>
          {items.map((n) => (
            <div className="flowItem" key={n.id}>
              <Bell />
              <div>
                {n.seen ? n.message : <b>{n.message}</b>}
                <small>
                  {date(n.available)} · {n.delivery}
                </small>
              </div>
              {!n.seen && (
                <button
                  className="text"
                  disabled={busy}
                  onClick={() => save("notifications/" + n.id + "/read", {})}
                >
                  Mark read
                </button>
              )}
            </div>
          ))}
          {!items.length && (
            <div className="blank">
              <Bell />
              No notifications yet
            </div>
          )}
        </section>
      ) : tab === "Delivery" ? (
        <section>
          <h2>Email delivery history</h2>
          {deliveries.map((d, i) => (
            <div className="flowItem" key={i}>
              <Send />
              <div>
                <b>{d.delivery}</b>
                <small>
                  {d.id} · {date(d.created || d.available)}
                </small>
                {d.outcome && (
                  <p>
                    Attempt {d.attempt} · {d.outcome}
                  </p>
                )}
              </div>
            </div>
          ))}
          {!deliveries.length && (
            <div className="blank">
              <Send />
              No email attempts yet
            </div>
          )}
        </section>
      ) : (
        <section>
          <h2>
            {my
              ? "My requests"
              : reviewed
                ? "Previously reviewed"
                : "Awaiting your decision"}
          </h2>
          {visible.map((row) => (
            <div className="flowItem" key={row.id}>
              <Clock3 />
              <div>
                <b>{row.subject}</b>
                <p>
                  {row.name} · {row.label} · {row.currency} {row.amount}
                </p>
                <small>
                  {row.state} · Stage {row.stage} ·{" "}
                  {row.due ? "Due " + date(row.due) : date(row.created)}
                </small>
              </div>
              <button className="text" onClick={() => open("Review", row)}>
                {my || reviewed ? "Details" : "Review"}
              </button>
            </div>
          ))}
          {!visible.length && (
            <div className="blank">
              <ClipboardCheck />
              <b>
                {my
                  ? "No requests submitted"
                  : reviewed
                    ? "No previous decisions"
                    : "You’re all caught up"}
              </b>
              {!rules.length && (
                <p>
                  {admin
                    ? "Publish a workflow to start collecting requests."
                    : "An administrator can publish workflows."}
                </p>
              )}
              {admin && !rules.length && (
                <button
                  className="text"
                  onClick={() => open("Publish workflow")}
                >
                  Create workflow
                </button>
              )}
            </div>
          )}
        </section>
      )}
    </div>
  );
}
