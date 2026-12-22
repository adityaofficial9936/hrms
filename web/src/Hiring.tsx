import { useEffect, useState, type FormEvent } from "react";
import {
  ArrowLeft,
  ClipboardList,
  Plus,
  X,
  BriefcaseBusiness,
} from "lucide-react";
type Row = Record<string, any>;
type Api = (path: string, body?: Row, patch?: boolean) => Promise<any>;
type Work = { d: Row; api: Api; refresh: () => Promise<void> };
const value = (e: FormEvent<HTMLFormElement>) =>
  Object.fromEntries(new FormData(e.currentTarget));
const timestamp = (time: string) => new Date(time).toLocaleString();
export function JobFields({
  reviewers,
  hr,
  me,
  currency,
}: {
  reviewers: Row[];
  hr: boolean;
  me: number;
  currency: string;
}) {
  return (
    <>
      <label>
        Job description
        <textarea name="description" rows={4} maxLength={2000} />
      </label>
      <label>
        Visibility
        <select name="internal_only">
          <option value="false">Public careers</option>
          <option value="true">Internal opportunities</option>
        </select>
      </label>
      <label>
        Required interview scorecards
        <input
          type="number"
          name="min_rounds"
          min={0}
          max={10}
          defaultValue="0"
          required
        />
      </label>
      <label>
        Assessment policy
        <select name="require_pass">
          <option value="false">Optional</option>
          <option value="true">
            Pass required before selection · portal applicants only
          </option>
        </select>
      </label>
      {hr && (
        <label>
          Recruiter
          <select name="recruiter" defaultValue={me}>
            {reviewers.map((r) => (
              <option key={r.id} value={r.id}>
                {r.name}
              </option>
            ))}
          </select>
        </label>
      )}
      <label>
        Hiring budget ({currency})
        <input
          name="budget"
          min=".01"
          type="number"
          step=".01"
          placeholder="Optional"
        />
      </label>
      <small>
        {hr
          ? "Budgeted openings need a second HR reviewer."
          : "HR approval is required before publication."}
      </small>
    </>
  );
}
export function OpportunityList({ d, api }: { d: Row; api: Api }) {
  const [job, pick] = useState<Row>(),
    [error, fail] = useState(""),
    [done, saved] = useState<Row>(),
    [busy, wait] = useState(false);
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    wait(true);
    fail("");
    try {
      saved(await api("internal-jobs", { ...value(e), job: job!.id }));
    } catch (err: any) {
      fail(err.message);
    } finally {
      wait(false);
    }
  }
  return (
    <section className="workforce">
      <h1>Internal opportunities</h1>
      <p>
        Apply using your work email or refer a colleague with their permission.
      </p>
      {job ? (
        <>
          <button
            className="text"
            onClick={() => {
              pick(undefined);
              saved(undefined);
              fail("");
            }}
          >
            <ArrowLeft />
            All roles
          </button>
          <h2>{job.title}</h2>
          <p>{job.description}</p>
          {done ? (
            <div className="flowStack">
              <b>Application recorded</b>
              {done.code && (
                <>
                  <p>Save this private code for the candidate portal.</p>
                  <code>{done.code}</code>
                  <a
                    href={
                      (d.slug
                        ? "/?company=" + encodeURIComponent(d.slug)
                        : "/") + "#careers"
                    }
                    target="_blank"
                    rel="noreferrer"
                  >
                    Open candidate portal
                  </a>
                </>
              )}
            </div>
          ) : (
            <form className="flowStack" onSubmit={submit}>
              <label>
                Applicant name
                <input
                  name="name"
                  defaultValue={d.me.name}
                  required
                  maxLength={100}
                />
              </label>
              <label>
                Applicant email
                <input
                  name="email"
                  type="email"
                  required
                  defaultValue={d.me.email}
                />
              </label>
              <label>
                Skills and experience
                <textarea name="summary" maxLength={3000} />
              </label>
              <button className="primary" disabled={busy}>
                Submit application
              </button>
            </form>
          )}
          {error && <p role="alert">{error}</p>}
        </>
      ) : d.internalJobs.length ? (
        d.internalJobs.map((j: Row) => (
          <div key={j.id} className="flowItem">
            <BriefcaseBusiness />
            <div>
              <b>{j.title}</b>
              <small>
                {j.department} · {j.location}
              </small>
            </div>
            <button className="text" onClick={() => pick(j)}>
              Apply or refer
            </button>
          </div>
        ))
      ) : (
        <div className="blank">
          <BriefcaseBusiness />
          No internal openings
        </div>
      )}
    </section>
  );
}
function Question({ index, remove }: { index: number; remove?: () => void }) {
  const [type, change] = useState("MCQ");
  return (
    <fieldset className="flowStack">
      <legend>Question {index + 1}</legend>
      <div className="flowActions">
        <label>
          Section
          <input
            required
            maxLength={80}
            name={"section" + index}
            defaultValue="General"
          />
        </label>
        <label>
          Type
          <select
            name={"kind" + index}
            value={type}
            onChange={(e) => change(e.target.value)}
          >
            {["MCQ", "Aptitude", "Written", "Coding"].map((k) => (
              <option key={k}>{k}</option>
            ))}
          </select>
        </label>
        {remove && (
          <button type="button" aria-label="Remove question" onClick={remove}>
            <X />
          </button>
        )}
      </div>
      <label>
        Question text
        <textarea required name={"prompt" + index} rows={3} maxLength={1000} />
      </label>
      {["MCQ", "Aptitude"].includes(type) ? (
        <>
          <label>
            Choices · one per line, 2 to 6
            <textarea
              required
              rows={4}
              name={"options" + index}
              maxLength={1505}
            />
          </label>
          <label>
            Correct choice number
            <input
              name={"correct" + index}
              type="number"
              required
              min={1}
              max={6}
              defaultValue={1}
            />
          </label>
        </>
      ) : (
        <small>Manual evaluation · submitted text is never executed.</small>
      )}
    </fieldset>
  );
}
export function Assessments({ d, api, refresh }: Work) {
  const [editor, edit] = useState(false),
    [ids, set] = useState([0]),
    [error, fail] = useState(""),
    [busy, wait] = useState(false);
  async function publish(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const data = value(e);
    wait(true);
    fail("");
    try {
      const questions = ids.map((_, i) => ({
        section: data["section" + i],
        kind: data["kind" + i],
        prompt: data["prompt" + i],
        options: String(data["options" + i] || "")
          .split("\n")
          .map((s) => s.trim())
          .filter(Boolean),
        correct: data["correct" + i] ? Number(data["correct" + i]) - 1 : null,
      }));
      await api("applications/tests", {
        title: data.title,
        minutes: data.minutes,
        pass_percent: data.pass_percent,
        penalty: data.penalty,
        questions,
      });
      await refresh();
      edit(false);
      set([0]);
    } catch (e: any) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  return (
    <div className="workforce">
      <div className="row">
        <div>
          <h1>Assessments</h1>
          <p>
            Reusable tests with random question order and one attempt per
            candidate.
          </p>
        </div>
        <button
          className={editor ? "text" : "primary"}
          onClick={() => {
            edit(!editor);
            set([0]);
            fail("");
          }}
        >
          {editor ? (
            <>
              <X />
              Cancel
            </>
          ) : (
            <>
              <Plus />
              New assessment
            </>
          )}
        </button>
      </div>
      {editor ? (
        <section className="flowPanel">
          <h2>Assessment settings</h2>
          <form className="flowStack" onSubmit={publish}>
            <label>
              Assessment name
              <input name="title" required maxLength={100} />
            </label>
            <div className="flowActions">
              <label>
                Minutes
                <input
                  type="number"
                  min="1"
                  max="240"
                  required
                  name="minutes"
                  defaultValue="30"
                />
              </label>
              <label>
                Pass %
                <input
                  type="number"
                  required
                  min="1"
                  max="100"
                  name="pass_percent"
                  defaultValue="70"
                />
              </label>
              <label>
                Wrong answer penalty
                <input
                  type="number"
                  min="0"
                  max="100"
                  name="penalty"
                  required
                  defaultValue="0"
                />
              </label>
            </div>
            <small>
              Each question is worth 100 points. Incorrect choices deduct the
              penalty. Skipped choices earn zero.
            </small>
            {ids.map((id, i) => (
              <Question
                key={id}
                index={i}
                remove={
                  ids.length > 1
                    ? () => set(ids.filter((k) => k !== id))
                    : undefined
                }
              />
            ))}
            {error && <p role="alert">{error}</p>}
            <div className="flowActions">
              {ids.length < 40 && (
                <button
                  type="button"
                  className="text"
                  onClick={() => set([...ids, Math.max(...ids) + 1])}
                >
                  <Plus />
                  Add question
                </button>
              )}
              <button className="primary" disabled={busy}>
                Publish assessment
              </button>
            </div>
          </form>
        </section>
      ) : (
        <section>
          <h2>Assessment library</h2>
          {d.assessments.map((t: Row) => (
            <div className="flowItem" key={t.id}>
              <ClipboardList />
              <div>
                <b>{t.title}</b>
                <small>
                  {t.minutes} minutes · Pass at {t.pass_percent}% · {t.penalty}{" "}
                  point penalty
                </small>
              </div>
            </div>
          ))}
          {!d.assessments.length && (
            <div className="blank">
              <ClipboardList />
              Create a test to invite candidates from their hiring file.
            </div>
          )}
        </section>
      )}
    </div>
  );
}
export function FileView({
  d,
  api,
  refresh,
  r,
  back,
}: Work & { r: Row; back: () => void }) {
  const [file, load] = useState<Row>(),
    [tab, select] = useState("Timeline"),
    [error, fail] = useState(""),
    [busy, wait] = useState(false),
    [version, advance] = useState(0);
  const base = "applications/" + r.id;
  const hr = ["ADMIN", "HR"].includes(d.me.access_role);
  const active = [
    "Applied",
    "Under Review",
    "Shortlisted",
    "Interview",
  ].includes(r.stage);
  const editable =
    active || ["Selected", "Offer Accepted", "Onboarding"].includes(r.stage);
  useEffect(() => {
    let live = true;
    api(base)
      .then((v) => {
        if (live) load(v);
      })
      .catch((e) => {
        if (live) fail(e.message);
      });
    return () => {
      live = false;
    };
  }, [base, version]);
  function send(path: string, defaults: Row = {}) {
    return async (e: FormEvent<HTMLFormElement>) => {
      e.preventDefault();
      const f = e.currentTarget;
      wait(true);
      fail("");
      try {
        await api(
          base + "/" + path,
          { ...defaults, ...value(e) },
          path === "status",
        );
        await refresh();
        advance((v) => v + 1);
        f.reset();
      } catch (e: any) {
        fail(e.message);
      } finally {
        wait(false);
      }
    };
  }
  const verification = (
    <form
      className="flowStack"
      onSubmit={send("events", { kind: "Verification" })}
    >
      <label>
        Background verification
        <select name="text" defaultValue={r.verification}>
          <option disabled>Not started</option>
          <option>Pending</option>
          <option>Cleared</option>
          <option>Review required</option>
        </select>
      </label>
      <button disabled={busy} className="text">
        Save verification
      </button>
    </form>
  );
  const offer = file?.offers[0];
  return (
    <div className="workforce hiringFile">
      <button className="text" onClick={back}>
        <ArrowLeft />
        Back to list
      </button>
      <div className="row">
        <div>
          <h1>{r.name}</h1>
          <p>
            {r.title} · {r.email} · {r.source_name || "Existing applicant"}
          </p>
        </div>
        <sup>{r.stage}</sup>
      </div>
      <div className="tabs">
        {["Timeline", "Interview rounds", "Tests", "Offer"].map((t) => (
          <button
            key={t}
            aria-pressed={tab === t}
            onClick={() => {
              select(t);
              fail("");
            }}
          >
            {t}
          </button>
        ))}
      </div>
      {error && <p role="alert">{error}</p>}
      {!file ? (
        <p>Loading hiring file…</p>
      ) : tab === "Timeline" ? (
        <div className="grid">
          <section>
            <h2>Candidate history</h2>
            {file.events.map((a: Row, i: number) => (
              <div className="flowItem" key={i}>
                <div>
                  <b>{a.kind}</b>
                  <small>
                    {timestamp(a.created)} · {a.name || "Candidate portal"}
                  </small>
                  <p>{a.detail}</p>
                </div>
              </div>
            ))}
            {!file.events.length && <p>No recorded activity yet.</p>}
          </section>
          <section>
            <h2>Experience and skills</h2>
            <p>{file.summary || "No summary supplied."}</p>
            {editable && (
              <form className="flowStack" onSubmit={send("events")}>
                <label>
                  Visibility
                  <select name="kind">
                    <option value="Note">Private hiring note</option>
                    {r.portal && (
                      <option value="Message">Candidate portal message</option>
                    )}
                  </select>
                </label>
                <label>
                  Text
                  <textarea name="text" rows={4} required maxLength={1000} />
                </label>
                <button disabled={busy} className="primary">
                  Post update
                </button>
              </form>
            )}
            {hr && editable ? (
              verification
            ) : (
              <p>Verification · {r.verification}</p>
            )}
          </section>
        </div>
      ) : tab === "Interview rounds" ? (
        <section>
          <h2>Interview rounds</h2>
          {["Shortlisted", "Interview"].includes(r.stage) && (
            <form
              className="flowStack"
              onSubmit={send("status", { stage: "Interview" })}
            >
              <label>
                Round name
                <input name="label" maxLength={80} required />
              </label>
              <label>
                Interview panel
                <input name="panel" maxLength={300} required />
              </label>
              <label>
                Interview time (IST)
                <input name="interview" type="datetime-local" required />
              </label>
              <button disabled={busy} className="primary">
                Schedule round
              </button>
            </form>
          )}
          {file.rounds.map((round: Row) => (
            <div className="flowItem" key={round.id}>
              <div>
                <h2>
                  {round.label} · {round.scheduled.replace("T", " ")} IST
                </h2>
                <p>{round.panel}</p>
                {round.rating ? (
                  <p>
                    {round.rating}/5 · {round.feedback}
                  </p>
                ) : (
                  r.stage === "Interview" && (
                    <>
                      <form
                        className="flowStack"
                        onSubmit={send("status", {
                          stage: "Interview",
                          round: round.id,
                        })}
                      >
                        <label>
                          New time (IST)
                          <input
                            required
                            name="interview"
                            type="datetime-local"
                          />
                        </label>
                        <button disabled={busy} className="text">
                          Reschedule round
                        </button>
                      </form>
                      <form
                        className="flowStack"
                        onSubmit={send("events", {
                          kind: "Scorecard",
                          round: round.id,
                        })}
                      >
                        <label>
                          Rating out of 5
                          <input
                            required
                            type="number"
                            min={1}
                            max={5}
                            name="rating"
                          />
                        </label>
                        <label>
                          Interview feedback
                          <textarea name="text" required maxLength={1000} />
                        </label>
                        <button className="primary" disabled={busy}>
                          Save scorecard
                        </button>
                      </form>
                    </>
                  )
                )}
              </div>
            </div>
          ))}
          {!file.rounds.length && (
            <p>Schedule rounds after shortlisting the candidate.</p>
          )}
        </section>
      ) : tab === "Tests" ? (
        <section>
          <h2>Candidate assessments</h2>
          {active && r.portal && d.assessments.length ? (
            <form className="flowStack" onSubmit={send("invite")}>
              <label>
                Assessment
                <select required name="assessment">
                  {d.assessments.map((t: Row) => (
                    <option key={t.id} value={t.id}>
                      {t.title}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                Evaluator
                <select name="evaluator" defaultValue={d.me.id}>
                  {d.reviewers
                    .filter(
                      (u: Row) =>
                        u.access_role !== "RECRUITER" ||
                        u.id ===
                          d.jobs.find((j: Row) => j.id === r.job)?.recruiter,
                    )
                    .map((u: Row) => (
                      <option key={u.id} value={u.id}>
                        {u.name}
                      </option>
                    ))}
                </select>
              </label>
              <label>
                Invitation valid for (days)
                <input
                  name="days"
                  required
                  type="number"
                  min={1}
                  max={90}
                  defaultValue={7}
                />
              </label>
              <button disabled={busy} className="primary">
                Invite in portal
              </button>
            </form>
          ) : (
            <p>
              Invitations require a published assessment and an active portal
              application before selection.
            </p>
          )}
          {file.tests.map((test: Row) => {
            const max =
              test.items?.filter((q: Row) => !q.options.length).length * 100;
            return (
              <div className="flowItem" key={test.id}>
                <div>
                  <h2>
                    {test.title} · {test.state}
                  </h2>
                  <small>
                    Invited {timestamp(test.invited)} ·{" "}
                    {test.submitted
                      ? "Submitted " + timestamp(test.submitted)
                      : "Expires " + timestamp(test.deadline || test.expires)}
                  </small>
                  {test.items?.map((q: Row, i: number) => (
                    <p key={i}>
                      <b>{q.prompt}</b>
                      <br />
                      {(q.options.length
                        ? q.options[test.answers[i]]
                        : test.answers[i]) || "Unanswered"}
                    </p>
                  ))}
                  {test.score != null ? (
                    <p>
                      Score {test.score}% ·{" "}
                      {test.passed ? "Passed" : "Below threshold"} ·{" "}
                      {test.review}
                    </p>
                  ) : (
                    test.state === "In review" &&
                    test.evaluator === d.me.id && (
                      <form
                        className="flowStack"
                        onSubmit={send("grade", { test: test.id })}
                      >
                        <label>
                          Manual points out of {max}
                          <input
                            name="points"
                            required
                            type="number"
                            min={0}
                            max={max}
                          />
                        </label>
                        <label>
                          Evaluator feedback
                          <textarea name="review" required maxLength={1000} />
                        </label>
                        <button className="primary" disabled={busy}>
                          Finalize score
                        </button>
                      </form>
                    )
                  )}
                </div>
              </div>
            );
          })}
        </section>
      ) : (
        <section>
          <h2>Offer letter</h2>
          {offer ? (
            <>
              <p>{offer.terms}</p>
              <b>{offer.outcome}</b>
              {hr &&
                offer.outcome === "Pending" &&
                r.stage === "Selected" &&
                offer.author !== d.me.id && (
                  <div className="flowActions">
                    {["Approve", "Reject"].map((kind) => (
                      <form
                        key={kind}
                        onSubmit={send("events", {
                          kind,
                          text: kind + " offer",
                        })}
                      >
                        {kind === "Approve" && (
                          <label className="choice">
                            <input
                              type="checkbox"
                              required
                              name="verified"
                              value="true"
                            />{" "}
                            I verified the applicant’s identity and their
                            control of this portal code.
                          </label>
                        )}
                        <button className="primary" disabled={busy}>
                          {kind} offer
                        </button>
                      </form>
                    ))}
                  </div>
                )}
            </>
          ) : r.stage === "Selected" && r.portal ? (
            <form
              className="flowStack"
              onSubmit={send("events", { kind: "Offer" })}
            >
              <label>
                Letter for candidate
                <textarea
                  name="text"
                  required
                  rows={10}
                  maxLength={3000}
                  defaultValue={
                    "Dear " +
                    r.name +
                    ",\n\nWe are pleased to offer you the position of " +
                    r.title +
                    ".\n\n"
                  }
                />
              </label>
              <small>
                Verify the applicant’s identity before sharing terms. A
                different HR reviewer must approve this letter.
              </small>
              <button disabled={busy} className="primary">
                Request offer approval
              </button>
            </form>
          ) : (
            <p>Offer letters are available for selected portal applicants.</p>
          )}
        </section>
      )}
    </div>
  );
}
export function HiringReport({
  d,
  api,
  refresh,
  inspect,
}: Work & { inspect: (id: number) => void }) {
  const [tab, select] = useState("Openings"),
    [error, fail] = useState(""),
    [busy, wait] = useState(false);
  const hr = d.me.access_role !== "RECRUITER";
  const pool = d.applications.filter((a: Row) => a.pooled);
  async function changeAgency(event: FormEvent<HTMLFormElement>, id?: string) {
    event.preventDefault();
    const form = event.currentTarget;
    fail("");
    wait(true);
    try {
      await api(
        "jobs/agencies" + (id ? "/" + id + "/archive" : ""),
        value(event),
      );
      await refresh();
      form.reset();
    } catch (e: any) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }

  return (
    <section className="workforce">
      <h1>Hiring analytics</h1>
      <div className="tabs">
        {["Openings", "Talent pool", "Agencies"].map((t) => (
          <button key={t} aria-pressed={tab === t} onClick={() => select(t)}>
            {t}
          </button>
        ))}
      </div>
      {tab === "Talent pool" ? (
        <>
          <p>
            Applicants who opted into consideration for other roles during their
            90-day portal access period.
          </p>
          {pool.map((a: Row) => (
            <div className="flowItem" key={a.id}>
              <div>
                <b>{a.name}</b>
                <small>
                  {a.title} · {a.email}
                </small>
              </div>
              <button className="text" onClick={() => inspect(a.id)}>
                Hiring file
              </button>
            </div>
          ))}
          {!pool.length && <p>No active permissions yet.</p>}
        </>
      ) : tab === "Agencies" ? (
        <>
          {hr && (
            <form
              className="flowStack flowPanel"
              onSubmit={(e) => changeAgency(e)}
            >
              <label>
                Agency name
                <input required name="name" maxLength={100} />
              </label>
              <label>
                Contact email
                <input required name="contact" type="email" maxLength={150} />
              </label>
              <button className="primary" disabled={busy}>
                Register agency
              </button>
            </form>
          )}
          {error && <p role="alert">{error}</p>}
          {d.agencies.map((a: Row) => (
            <div key={a.id} className="flowItem">
              <div>
                <b>{a.name}</b>
                <p>
                  {a.contact} · {a.active ? "Active" : "Archived"}
                </p>
              </div>
              {hr && a.active && (
                <form onSubmit={(e) => changeAgency(e, a.id)}>
                  <button disabled={busy} className="text">
                    Archive
                  </button>
                </form>
              )}
            </div>
          ))}
          {!d.agencies.length && <p>No agencies registered.</p>}
        </>
      ) : (
        <>
          <p>
            Time to hire runs from application to employee conversion. Cost per
            hire uses the total recorded recruitment spend for each opening.
          </p>
          {d.jobs.map((job: Row) => {
            const list = d.applications.filter((a: Row) => a.job === job.id);
            const hires = list.filter((r: Row) => r.hired_at && r.applied_at);
            const count = list.filter(
              (r: Row) => r.stage === "Employee Created",
            ).length;
            return (
              <div className="flowItem" key={job.id}>
                <BriefcaseBusiness />
                <div>
                  <b>
                    {job.title} · {job.department}
                  </b>
                  <p>
                    {list.length} applications ·{" "}
                    {list.filter((r: Row) => r.stage === "Interview").length}{" "}
                    interviewing ·{" "}
                    {
                      list.filter((r: Row) => r.stage === "Employee Created")
                        .length
                    }{" "}
                    hires
                  </p>
                  <small>
                    {job.min_rounds} required scorecards ·{" "}
                    {job.require_pass
                      ? "Passing assessment required"
                      : "Optional assessment"}
                    <br />
                    Average time to hire ·{" "}
                    {hires.length
                      ? (
                          hires.reduce(
                            (n: number, a: Row) =>
                              n +
                              Date.parse(a.hired_at) -
                              Date.parse(a.applied_at),
                            0,
                          ) /
                          86400000 /
                          hires.length
                        ).toFixed(1) + " days"
                      : "—"}{" "}
                    · Cost per hire ·{" "}
                    {count && job.hiring_cost != null
                      ? job.currency +
                        " " +
                        (job.hiring_cost / count).toFixed(2)
                      : "—"}
                  </small>
                </div>
              </div>
            );
          })}
        </>
      )}
    </section>
  );
}
