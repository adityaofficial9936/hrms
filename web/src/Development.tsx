import { useState, useEffect, type FormEvent, type ReactNode } from "react";
import { Award, Printer, RefreshCw, Download } from "lucide-react";
type Row = Record<string, any>;
type Props = { api: (path: string, body?: Row) => Promise<any>; d: Row };
function useBoard(base: string, api: Props["api"]) {
  const [board, set] = useState<Row>(),
    [busy, wait] = useState(false),
    [message, notify] = useState("");
  async function load() {
    set(await api(base));
  }
  useEffect(() => {
    load().catch((e) => notify(e.message));
  }, []);
  async function send(path: string, body: Row = {}, form?: HTMLFormElement) {
    wait(true);
    notify("");
    try {
      const result = await api(base + "/" + path, body);
      await load();
      form?.reset();
      if (form) delete form.dataset.courseKey;
      notify(
        result?.passed === false
          ? "Answer incorrect. Review the lesson and try again."
          : result?.passed
            ? "Completed. Your certificate is ready."
            : "Saved",
      );
    } catch (e: any) {
      notify(e.message);
    } finally {
      wait(false);
    }
  }
  function submit(path: string) {
    return (e: FormEvent<HTMLFormElement>) => {
      e.preventDefault();
      const f = e.currentTarget,
        fd = new FormData(f),
        b: Row = Object.fromEntries(fd);
      for (const k of ["peer", "due", "material", "video", "calibrated"])
        if (b[k] === "") b[k] = null;
      if (fd.has("learners")) {
        b.learners = fd.getAll("learners").map(Number);
        b.mandatory = fd.has("mandatory");
      }
      if (path === "courses")
        b.id = f.dataset.courseKey ||= crypto.randomUUID();
      send(path, b, f);
    };
  }
  const status = (
    <div className="flowActions">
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
      <span role="status">{message || (!board ? "Loading…" : "")}</span>
    </div>
  );
  return { board, busy, status, send, submit, notify };
}
const options = (rows: Row[]) =>
  rows.map((r) => (
    <option value={r.id} key={r.id}>
      {r.name} · #{r.id}
    </option>
  ));
function Tabs({
  names,
  tab,
  select,
}: {
  names: string[];
  tab: string;
  select: (s: string) => void;
}) {
  return (
    <div className="tabs">
      {names.map((t) => (
        <button key={t} aria-pressed={tab === t} onClick={() => select(t)}>
          {t}
        </button>
      ))}
    </div>
  );
}
export function Performance({ d, api }: Props) {
  const { board: b, busy, status, submit } = useBoard("performance", api);
  const [tab, select] = useState("Appraisals");
  if (!b) return status;
  const employees = d.employees.filter((e: Row) => e.active),
    me = d.me.id;
  const rows = b.files.filter((f: Row) =>
    tab === "History" ? f.published_at : !f.published_at,
  );
  return (
    <div className="timeOffice development">
      <div className="row">
        <Tabs
          names={["Appraisals", ...(b.staff ? ["Cycles"] : []), "History"]}
          tab={tab}
          select={select}
        />
        {status}
      </div>
      {tab === "Cycles" ? (
        <>
          <section>
            <details>
              <summary>New review cycle</summary>
              <form className="flowStack" onSubmit={submit("cycles")}>
                <div className="timeFields">
                  <label>
                    Cycle name
                    <input required name="title" maxLength={100} />
                  </label>
                  <label>
                    Frequency
                    <select name="cadence">
                      {["Monthly", "Quarterly", "Annual", "Custom"].map((k) => (
                        <option key={k}>{k}</option>
                      ))}
                    </select>
                  </label>
                  <label>
                    Opens
                    <input
                      required
                      type="date"
                      name="starts"
                      defaultValue={b.today}
                    />
                  </label>
                  <label>
                    Closes
                    <input required type="date" name="ends" min={b.today} />
                  </label>
                  <label>
                    Highest rating
                    <input
                      type="number"
                      required
                      name="scale"
                      min="2"
                      max="10"
                      defaultValue="5"
                    />
                  </label>
                  <label>
                    Self weight (%)
                    <input
                      type="number"
                      required
                      name="selfWeight"
                      min="0"
                      max="99"
                      defaultValue="20"
                    />
                  </label>
                  <label>
                    Peer weight (%)
                    <input
                      type="number"
                      required
                      name="peerWeight"
                      min="0"
                      max="99"
                      defaultValue="0"
                    />
                  </label>
                </div>
                <small>
                  The assigned manager receives the remaining weight. Set a
                  weight to zero to skip that assessment.
                </small>
                <button className="primary" disabled={busy}>
                  Create cycle
                </button>
              </form>
            </details>
          </section>
          {b.cycles.map((c: Row) => (
            <section key={c.id}>
              <h2>
                {c.title} · {c.cadence}
              </h2>
              <p>
                {c.starts} – {c.ends} ·{" "}
                {c.closed_at
                  ? "Closed"
                  : c.ends < b.today
                    ? "Expired"
                    : "Accepting assignments"}{" "}
                · {b.files.filter((f: Row) => f.cycle_id === c.id).length}{" "}
                assigned
              </p>
              {!c.closed_at && (
                <>
                  {c.ends >= b.today && (
                    <details>
                      <summary>Assign reviewers</summary>
                      <form
                        className="flowStack"
                        onSubmit={submit("cycles/" + c.id + "/assign")}
                      >
                        <div className="timeFields">
                          <label>
                            Employee
                            <select name="employee" required defaultValue="">
                              <option value="" disabled>
                                Choose employee
                              </option>
                              {options(employees)}
                            </select>
                          </label>
                          <label>
                            Manager
                            <select name="lead" required defaultValue="">
                              <option value="" disabled>
                                Choose reviewer
                              </option>
                              {options(
                                employees.filter((e: Row) =>
                                  ["ADMIN", "HR", "MANAGER"].includes(
                                    e.access_role,
                                  ),
                                ),
                              )}
                            </select>
                          </label>
                          {c.peer_weight > 0 && (
                            <label>
                              Peer
                              <select name="peer" required defaultValue="">
                                <option value="" disabled>
                                  Choose peer
                                </option>
                                {options(employees)}
                              </select>
                            </label>
                          )}
                        </div>
                        <small>
                          Publication requires a separate HR or admin reviewer
                          outside this assignment.
                        </small>
                        <button disabled={busy} className="primary">
                          Assign review
                        </button>
                      </form>
                    </details>
                  )}
                  {c.starts <= b.today && (
                    <details>
                      <summary>Close cycle</summary>
                      <form
                        className="flowStack"
                        onSubmit={submit("cycles/" + c.id + "/close")}
                      >
                        <label className="choice">
                          <input type="checkbox" required />I understand that no
                          further feedback can be submitted.
                        </label>
                        <button className="primary" disabled={busy}>
                          Confirm closure
                        </button>
                      </form>
                    </details>
                  )}
                </>
              )}
            </section>
          ))}
        </>
      ) : (
        <>
          {!rows.length && (
            <section className="blank">
              No {tab === "History" ? "published results" : "active appraisals"}{" "}
              to show.
            </section>
          )}
          {rows.map((f: Row) => {
            const owner = me === f.employee,
              lead = me === f.lead_id;
            const role = f.peer_task
              ? "Peer"
              : lead
                ? "Manager"
                : owner && f.self_weight
                  ? "Self"
                  : "";
            const active =
              !f.closed_at && f.starts <= b.today && b.today <= f.ends;
            const editable = active && (owner || lead) && !f.frozen;
            const goals = b.goals.filter((g: Row) => g.appraisal === f.id),
              ratings = b.ratings.filter((v: Row) => v.appraisal === f.id);
            const result = b.results.find((r: Row) => r.id === f.id);
            const expected =
              1 + Number(f.self_weight > 0) + Number(f.peer_weight > 0);
            const score =
              ratings.reduce(
                (n: number, r: Row) =>
                  n +
                  r.rating *
                    (r.role_name === "Self"
                      ? f.self_weight
                      : r.role_name === "Peer"
                        ? f.peer_weight
                        : 100 - f.self_weight - f.peer_weight),
                0,
              ) / 100;
            return (
              <section key={f.id}>
                <div className="row">
                  <h2>
                    {f.name} · {f.title}
                  </h2>
                  <b>
                    {f.published_at
                      ? "Published"
                      : f.closed_at
                        ? "Closed"
                        : active
                          ? "Open"
                          : f.starts > b.today
                            ? "Scheduled"
                            : "Expired"}
                  </b>
                </div>
                <p>
                  {f.starts} – {f.ends} · Self {f.self_weight}% · Peer{" "}
                  {f.peer_weight}% · Manager{" "}
                  {100 - f.self_weight - f.peer_weight}%
                </p>
                {goals.map((g: Row) => (
                  <div className="goalLine" key={g.id}>
                    <div>
                      <b>
                        {g.kind} · {g.objective}
                      </b>
                      <p>
                        {g.achieved} of {g.target_value}
                      </p>
                      <progress value={g.achieved} max={g.target_value} />
                    </div>
                    {editable && (
                      <form
                        className="flowActions"
                        onSubmit={submit(f.id + "/goals/" + g.id)}
                      >
                        <input
                          aria-label="Achieved"
                          type="number"
                          name="achieved"
                          min="0"
                          required
                          defaultValue={g.achieved}
                        />
                        <button className="text" disabled={busy}>
                          Update
                        </button>
                      </form>
                    )}
                  </div>
                ))}
                {editable && (
                  <details>
                    <summary>Add objective</summary>
                    <form
                      className="flowStack"
                      onSubmit={submit(f.id + "/goals")}
                    >
                      <div className="timeFields">
                        <label>
                          Type
                          <select name="kind">
                            <option>Goal</option>
                            <option>KPI</option>
                            <option>OKR</option>
                            {lead && (
                              <option value="Team">
                                Team · all assigned in this department
                              </option>
                            )}
                          </select>
                        </label>
                        <label>
                          Objective
                          <input required maxLength={300} name="objective" />
                        </label>
                        <label>
                          Target
                          <input name="target" type="number" min="1" required />
                        </label>
                      </div>
                      <button className="primary" disabled={busy}>
                        Save objective
                      </button>
                    </form>
                  </details>
                )}
                {ratings.map((r: Row) => (
                  <div className="payEntry" key={r.role_name}>
                    <b>
                      {r.role_name} · {r.rating}/{f.scale_max}
                    </b>
                    <p>{r.remarks}</p>
                  </div>
                ))}
                {role && active && !ratings.length && goals.length > 0 && (
                  <details>
                    <summary>{role} assessment</summary>
                    <form
                      className="flowStack"
                      onSubmit={submit(f.id + "/rate")}
                    >
                      <label>
                        Rating out of {f.scale_max}
                        <input
                          name="rating"
                          type="number"
                          min="1"
                          max={f.scale_max}
                          required
                        />
                      </label>
                      <label>
                        Feedback
                        <textarea required name="remarks" maxLength={1000} />
                      </label>
                      <small>
                        Submitting freezes the objectives. Feedback is final and
                        visible to independent HR reviewers.
                      </small>
                      <button disabled={busy} className="primary">
                        Submit assessment
                      </button>
                    </form>
                  </details>
                )}
                {b.staff &&
                  !owner &&
                  !lead &&
                  !f.peer_task &&
                  !f.published_at && (
                    <p>
                      {ratings.length} of {expected} assessments ·{" "}
                      {ratings.length === expected
                        ? "Weighted score " + score + " / " + f.scale_max
                        : "Awaiting feedback"}
                    </p>
                  )}
                {b.staff &&
                  !owner &&
                  !lead &&
                  !f.peer_task &&
                  f.closed_at &&
                  !f.published_at &&
                  ratings.length === expected && (
                    <details>
                      <summary>Review and publish</summary>
                      <form
                        className="flowStack"
                        onSubmit={submit(f.id + "/publish")}
                      >
                        <label>
                          Employee-facing summary and action plan
                          <textarea required name="summary" maxLength={1000} />
                        </label>
                        <div className="timeFields">
                          <label>
                            Calibrated score (optional)
                            <input
                              name="calibrated"
                              type="number"
                              min="1"
                              max={f.scale_max}
                              step="0.01"
                              placeholder={String(score)}
                            />
                          </label>
                          <label>
                            Recommendation
                            <select name="recommendation">
                              {[
                                "Development",
                                "Improvement",
                                "Promotion review",
                                "Compensation review",
                              ].map((k) => (
                                <option key={k}>{k}</option>
                              ))}
                            </select>
                          </label>
                          <label>
                            Follow-up date
                            <input type="date" name="due" min={b.today} />
                          </label>
                        </div>
                        <button className="primary" disabled={busy}>
                          Publish result
                        </button>
                      </form>
                    </details>
                  )}
                {result && (
                  <div className="payEntry">
                    <b>
                      Final score {result.result}/{f.scale_max} ·{" "}
                      {result.recommendation}
                    </b>
                    <p>{result.summary}</p>
                    {result.plan_due && (
                      <small>Follow up by {result.plan_due}</small>
                    )}
                  </div>
                )}
              </section>
            );
          })}
        </>
      )}
      <h2>Standalone goals</h2>
    </div>
  );
}
export function Learning({
  api,
  d,
  open,
}: Props & { open: (m: { title: string; body: ReactNode }) => void }) {
  const {
    board: b,
    busy,
    status,
    submit,
    send,
    notify,
  } = useBoard("learning", api);
  const [tab, select] = useState("My training"),
    [filter, find] = useState(""),
    [month, choose] = useState("");
  if (!b) return status;
  const all: Row[] = b.enrollments.map((e: Row) => ({
    ...e,
    course: b.courses.find((c: Row) => c.id === e.course_id),
  }));
  const mine = all.filter((e) => e.learner === d.me.id),
    complete = mine.filter((e) => e.completed);
  const matches = (r: Row) =>
    [r.title, r.category, r.skill]
      .join(" ")
      .toLowerCase()
      .includes(filter.trim().toLowerCase());
  const period = month || b.today.slice(0, 7);
  const skills = new Map<string, Row>();
  for (const e of all) {
    const key = e.learner + ":" + e.course.skill.toLowerCase();
    const item = skills.get(key) || {
      name: e.name,
      learner: e.learner,
      skill: e.course.skill,
      completed: 0,
      total: 0,
    };
    item.total++;
    if (e.completed) item.completed++;
    skills.set(key, item);
  }
  async function download(c: Row) {
    try {
      const blob = await api("documents/" + c.material + "/download", {});
      const a = document.createElement("a");
      a.href = URL.createObjectURL(blob);
      a.download = "lesson-" + c.id + "." + c.extension;
      a.click();
      setTimeout(() => URL.revokeObjectURL(a.href), 1000);
    } catch (e: any) {
      notify(e.message);
    }
  }
  function certificate(e: Row) {
    open({
      title: "Certificate of completion",
      body: (
        <div className="trainingCertificate">
          <Award size={48} />
          <p>{b!.company}</p>
          <h2>{e.recipient}</h2>
          <p>Completed the internal course</p>
          <h2>{e.course.title}</h2>
          <p>
            Version {e.course.revision} · {e.course.skill}
          </p>
          <p>{new Date(e.completed).toLocaleDateString()}</p>
          <small>{e.certificate}</small>
          <button
            type="button"
            onClick={() => window.print()}
            className="primary"
          >
            <Printer size={16} />
            Print or save PDF
          </button>
        </div>
      ),
    });
  }
  return (
    <div className="timeOffice development">
      <div className="row">
        <h1>Learning</h1>
        {status}
      </div>
      <div className="leaveCards">
        {[
          ["Assigned", mine.length],
          ["Completed", complete.length],
          [
            "Mandatory remaining",
            mine.filter((e) => e.mandatory && !e.completed).length,
          ],
        ].map(([k, n]) => (
          <section key={k}>
            <small>{k}</small>
            <p>
              <strong>{n}</strong>
            </p>
          </section>
        ))}
      </div>
      <Tabs
        names={[
          "My training",
          "Calendar",
          "Skills",
          ...(b.staff ? ["Courses", "Assignments"] : []),
        ]}
        tab={tab}
        select={(t) => {
          select(t);
          find("");
        }}
      />
      {tab === "Courses" && (
        <section>
          <details>
            <summary>Publish course</summary>
            <form className="flowStack" onSubmit={submit("courses")}>
              <div className="timeFields">
                <label>
                  Course title
                  <input required maxLength={100} name="title" />
                </label>
                <label>
                  Category
                  <input required name="category" maxLength={60} />
                </label>
                <label>
                  Skill
                  <input required name="skill" maxLength={80} />
                </label>
              </div>
              <label>
                Lesson
                <textarea required name="lesson" maxLength={4000} rows={5} />
              </label>
              <div className="timeFields">
                <label>
                  Video link (optional)
                  <input
                    type="url"
                    name="video"
                    maxLength={500}
                    placeholder="https://"
                  />
                </label>
                <label>
                  Approved document
                  <select name="material">
                    <option value="">None</option>
                    {b.materials.map((m: Row) => (
                      <option key={m.id} value={m.id}>
                        {m.title} · v{m.revision}
                      </option>
                    ))}
                  </select>
                </label>
              </div>
              <small>
                Upload company-wide materials as policies in Documents. Only
                approved policies are available.
              </small>
              <div className="timeFields">
                <label>
                  Knowledge check
                  <input required name="question" maxLength={400} />
                </label>
                <label>
                  Expected answer
                  <input
                    required
                    name="solution"
                    maxLength={120}
                    autoComplete="off"
                  />
                </label>
              </div>
              <small>
                Publishing the same title creates a new version. Existing
                assignments keep their original lesson.
              </small>
              <button className="primary" disabled={busy}>
                Publish version
              </button>
            </form>
          </details>
        </section>
      )}
      {["My training", "Courses", "Assignments"].includes(tab) && (
        <input
          aria-label="Search training"
          placeholder="Search by course, category or skill"
          value={filter}
          onChange={(e) => find(e.target.value)}
        />
      )}
      {tab === "Courses" &&
        b.courses.filter(matches).map((c: Row) => (
          <section key={c.id}>
            <h2>
              {c.title} · v{c.revision}
            </h2>
            <p>
              {c.category} · {c.skill}
            </p>
            <details>
              <summary>Assign training</summary>
              <form
                className="flowStack"
                onSubmit={submit("courses/" + c.id + "/assign")}
              >
                <label>
                  Employees
                  <select multiple name="learners" required>
                    {options(d.employees.filter((e: Row) => e.active))}
                  </select>
                </label>
                <div className="timeFields">
                  <label>
                    Due date
                    <input required type="date" name="due" min={b.today} />
                  </label>
                  <label>
                    Cost per learner · {b.currency}
                    <input
                      type="number"
                      name="expense"
                      min="0"
                      step="0.01"
                      defaultValue="0"
                      required
                    />
                  </label>
                </div>
                <label className="choice">
                  <input type="checkbox" name="mandatory" />
                  Mandatory training
                </label>
                <button className="primary" disabled={busy}>
                  Assign course
                </button>
              </form>
            </details>
          </section>
        ))}
      {tab === "My training" && (
        <>
          {!mine.filter((e) => matches(e.course)).length && (
            <section className="blank">No matching courses assigned.</section>
          )}
          {mine
            .filter((e) => matches(e.course))
            .map((e) => {
              const c = e.course;
              return (
                <section key={e.id}>
                  <div className="row">
                    <h2>
                      {c.title} · v{c.revision}
                    </h2>
                    <b>
                      {e.completed
                        ? "Completed"
                        : e.due < b.today
                          ? "Overdue"
                          : e.started
                            ? "In progress"
                            : "Assigned"}
                    </b>
                  </div>
                  <p>
                    {c.category} · {c.skill} · Due {e.due}
                    {e.mandatory ? " · Mandatory" : ""}
                  </p>
                  {!e.started ? (
                    <button
                      disabled={busy}
                      className="primary"
                      onClick={() => send(e.id + "/start")}
                    >
                      Start lesson
                    </button>
                  ) : (
                    <>
                      <p className="lessonText">{c.lesson}</p>
                      <div className="flowActions">
                        {c.video && (
                          <a
                            href={c.video}
                            target="_blank"
                            rel="noopener noreferrer"
                          >
                            Open video ↗
                          </a>
                        )}
                        {c.material && (
                          <button className="text" onClick={() => download(c)}>
                            <Download size={16} />
                            Download material
                          </button>
                        )}
                      </div>
                      {!e.completed ? (
                        <form
                          className="flowStack"
                          onSubmit={submit(e.id + "/complete")}
                        >
                          <label>
                            {c.question}
                            <input
                              required
                              name="answer"
                              maxLength={120}
                              autoComplete="off"
                            />
                          </label>
                          <button className="primary" disabled={busy}>
                            Submit answer
                          </button>
                        </form>
                      ) : (
                        <>
                          <button
                            className="text"
                            onClick={() => certificate(e)}
                          >
                            <Award size={18} />
                            View certificate
                          </button>
                          {!e.stars ? (
                            <details>
                              <summary>Rate training</summary>
                              <form
                                className="flowStack"
                                onSubmit={submit(e.id + "/feedback")}
                              >
                                <label>
                                  Stars
                                  <select name="stars">
                                    {[5, 4, 3, 2, 1].map((k) => (
                                      <option key={k}>{k}</option>
                                    ))}
                                  </select>
                                </label>
                                <label>
                                  Course feedback
                                  <textarea
                                    required
                                    name="feedback"
                                    maxLength={400}
                                  />
                                </label>
                                <button className="primary" disabled={busy}>
                                  Submit feedback
                                </button>
                              </form>
                            </details>
                          ) : (
                            <p>Your rating · {e.stars}/5</p>
                          )}
                        </>
                      )}
                    </>
                  )}
                </section>
              );
            })}
        </>
      )}
      {tab === "Skills" && (
        <section>
          <h2>Skill coverage</h2>
          <p>
            Based on assigned course versions. Open items show outstanding
            training.
          </p>
          <div className="scroll">
            <table>
              <thead>
                <tr>
                  <th>Employee</th>
                  <th>Skill</th>
                  <th>Completed</th>
                  <th>Remaining</th>
                </tr>
              </thead>
              <tbody>
                {Array.from(skills.entries()).map(([k, v]) => (
                  <tr key={k}>
                    <td>
                      {v.name} · #{v.learner}
                    </td>
                    <td>{v.skill}</td>
                    <td>
                      {v.completed} / {v.total}
                    </td>
                    <td>{v.total - v.completed}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}
      {["Calendar", "Assignments"].includes(tab) && (
        <section>
          {tab === "Calendar" && (
            <label>
              Due in{" "}
              <input
                type="month"
                value={period}
                onChange={(e) => choose(e.target.value)}
              />
            </label>
          )}
          <div className="scroll">
            <table>
              <thead>
                <tr>
                  <th>Due</th>
                  <th>Employee</th>
                  <th>Course</th>
                  <th>Required</th>
                  <th>Status</th>
                  {b.staff && (
                    <>
                      <th>Cost</th>
                      <th>Feedback</th>
                    </>
                  )}
                </tr>
              </thead>
              <tbody>
                {all
                  .filter((e) =>
                    tab === "Calendar"
                      ? e.due.startsWith(period)
                      : matches(e.course),
                  )
                  .map((e) => (
                    <tr key={e.id}>
                      <td>{e.due}</td>
                      <td>{e.name}</td>
                      <td>
                        {e.course.title} · v{e.course.revision}
                      </td>
                      <td>{e.mandatory ? "Yes" : "No"}</td>
                      <td>
                        {e.completed
                          ? "Completed"
                          : e.due < b.today
                            ? "Overdue"
                            : e.started
                              ? "In progress"
                              : "Assigned"}
                      </td>
                      {b.staff && (
                        <>
                          <td>
                            {e.currency} {e.expense}
                          </td>
                          <td>
                            {e.stars ? e.stars + "/5 · " + e.feedback : "—"}
                          </td>
                        </>
                      )}
                    </tr>
                  ))}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </div>
  );
}
