import { useState, useEffect, type FormEvent } from "react";
import { ArrowLeft, ClipboardCheck, Plus, Check, UserPlus } from "lucide-react";
import { FileInput } from "./Documents";
type Row = Record<string, any>;
type Api = (path: string, body?: Row) => Promise<any>;
const induction = (v: string) =>
  new Intl.DateTimeFormat("en-IN", {
    dateStyle: "medium",
    timeStyle: "short",
    timeZone: "Asia/Kolkata",
  }).format(new Date(v));
export function Preboarding({
  plan,
  code,
  api,
  update,
}: {
  plan: Row;
  code: string;
  api: Api;
  update: (data: Row) => void;
}) {
  const [busy, wait] = useState(false),
    [error, fail] = useState("");
  async function send(e: FormEvent<HTMLFormElement>, upload = false) {
    e.preventDefault();
    wait(true);
    fail("");
    const form = e.currentTarget;
    try {
      if (upload)
        await api("careers/documents", { fileData: new FormData(form), code });
      update(
        await api("careers/portal", {
          code,
          action: upload ? "view" : "acknowledge",
          plan: plan.id,
        }),
      );
      form.reset();
    } catch (e: any) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  return (
    <div className="flowStack joining">
      <h2>Before your first day</h2>
      <p>
        Induction · {induction(plan.induction)} IST
        <br />
        Buddy · {plan.buddy}
        <br />
        Equipment · {plan.equipment}
        <br />
        Probation ends · {plan.probation}
      </p>
      <div>
        <h2>Employment agreement</h2>
        <p>{plan.agreement}</p>
      </div>
      <div>
        <h2>Company policy</h2>
        <p>{plan.policy}</p>
      </div>
      {plan.acknowledged ? (
        <p>
          Agreement and policy accepted on{" "}
          {new Date(plan.acknowledged).toLocaleString()}.
        </p>
      ) : (
        <form className="flowStack" onSubmit={(e) => send(e)}>
          <label className="choice">
            <input required type="checkbox" />I accept the employment agreement
            and acknowledge the policy above.
          </label>
          <button className="primary" disabled={busy}>
            Confirm acceptance
          </button>
        </form>
      )}
      {plan.evidence && (
        <>
          <h2>Required document · {plan.evidence}</h2>
          {plan.documents.map((doc: Row, i: number) => (
            <p key={i}>
              {doc.title} · {doc.state}
            </p>
          ))}
          {!plan.documents.some((r: Row) => r.state === "Approved") && (
            <form className="flowStack" onSubmit={(e) => send(e, true)}>
              <FileInput />
              <button disabled={busy} className="primary">
                Submit document
              </button>
            </form>
          )}
        </>
      )}
      {error && <p role="alert">{error}</p>}
    </div>
  );
}
export function Joining({
  d,
  api,
  refresh,
  shared,
  go,
}: {
  d: Row;
  api: Api;
  refresh: () => Promise<void>;
  shared: boolean;
  go: (p: string) => void;
}) {
  const [data, set] = useState<Row>(),
    [view, select] = useState("My tasks"),
    [chosen, choose] = useState<Row>(),
    [error, fail] = useState(""),
    [busy, wait] = useState(false),
    [info, say] = useState("");
  const load = async () => set(await api("onboarding"));
  useEffect(() => {
    load().catch((e) => fail(e.message));
  }, []);
  function tab(name: string, row?: Row) {
    choose(row);
    select(name);
    fail("");
    say("");
  }
  async function save(
    path: string,
    values: Row,
    message: string,
    next?: string,
  ) {
    if (busy) return;
    wait(true);
    fail("");
    say("");
    try {
      await api(path, values);
      await refresh();
      await load();
      if (next) tab(next);
      say(message);
    } catch (e: any) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  function submit(path: string, extra: Row, message: string, next?: string) {
    return (e: FormEvent<HTMLFormElement>) => {
      e.preventDefault();
      save(
        path,
        { ...Object.fromEntries(new FormData(e.currentTarget)), ...extra },
        message,
        next,
      );
    };
  }
  const employees = d.employees.filter((r: Row) => r.active);
  const staff = (name: string, label: string) => (
    <label>
      {label}
      <select name={name} required defaultValue="">
        <option value="" disabled>
          Choose employee
        </option>
        {employees
          .filter(
            (r: Row) =>
              name !== "hr" || ["ADMIN", "HR"].includes(r.access_role),
          )
          .map((r: Row) => (
            <option key={r.id} value={r.id}>
              {r.name} · #{r.id}
            </option>
          ))}
      </select>
    </label>
  );
  const candidates = (d.applications || []).filter(
    (r: Row) => r.stage === "Onboarding",
  );
  const position = (r: Row) => d.jobs.find((j: Row) => j.id === r.job);
  const plan = data?.plans?.find((p: Row) => p.applicant === chosen?.id);
  const docs =
    data?.documents?.filter((doc: Row) => doc.applicant === chosen?.id) || [];
  const steps = data?.steps?.filter((s: Row) => s.plan_id === plan?.id) || [];
  const ready =
    plan?.acknowledged &&
    steps.length === 2 &&
    steps.every((s: Row) => s.completed) &&
    (!plan.evidence || docs.some((doc: Row) => doc.state === "Approved"));
  return (
    <div className="workforce joining">
      <div className="row">
        <div>
          <h1>Onboarding</h1>
          <p>
            Coordinate first-day tasks and prepare new employees for joining.
          </p>
        </div>
        {data?.templates && (
          <button className="primary" onClick={() => tab("New template")}>
            <Plus />
            New template
          </button>
        )}
      </div>
      <div className="tabs">
        {[
          "My tasks",
          ...(data?.templates ? ["New hires", "Templates"] : []),
        ].map((t) => (
          <button key={t} aria-pressed={view === t} onClick={() => tab(t)}>
            {t}
            {t === "New hires" && <sup>{candidates.length}</sup>}
          </button>
        ))}
        <button onClick={() => load().catch((e) => fail(e.message))}>
          Refresh
        </button>
      </div>
      {error && <p role="alert">{error}</p>}
      {info && <p role="status">{info}</p>}
      {!data ? (
        <p>Loading tasks…</p>
      ) : view === "My tasks" ? (
        <section>
          <h2>Assigned to me</h2>
          {!data.tasks.length && (
            <div className="blank">
              <ClipboardCheck />
              No onboarding tasks assigned
            </div>
          )}
          {data.tasks.map((t: Row) => (
            <div key={t.id} className="flowItem">
              <ClipboardCheck />
              <div>
                <b>
                  {t.name} · {t.team}
                </b>
                <p>{t.instruction}</p>
                <small>
                  {t.title} · Induction {induction(t.induction)} IST ·{" "}
                  {t.equipment}
                </small>
              </div>
              {t.completed ? (
                <b>Completed</b>
              ) : (
                <button
                  className="text"
                  disabled={busy}
                  onClick={() =>
                    save("onboarding/tasks/" + t.id, {}, "Task completed.")
                  }
                >
                  <Check />
                  Mark complete
                </button>
              )}
            </div>
          ))}
        </section>
      ) : view === "New template" ? (
        <section className="flowPanel">
          <h2>New department checklist</h2>
          <form
            className="flowStack"
            onSubmit={submit(
              "onboarding/templates",
              {},
              "Template created.",
              "Templates",
            )}
          >
            <label>
              Template name
              <input required name="title" maxLength={100} />
            </label>
            <label>
              Department
              <select name="department" required>
                {d.departments.map((r: Row) => (
                  <option key={r.name}>{r.name}</option>
                ))}
              </select>
            </label>
            <label>
              Employment agreement
              <textarea required name="agreement" rows={4} maxLength={3000} />
            </label>
            <label>
              Company policy
              <textarea required name="policy" rows={4} maxLength={3000} />
            </label>
            <label>
              HR task
              <input required name="hr_task" maxLength={200} />
            </label>
            <label>
              IT task
              <input required name="it_task" maxLength={200} />
            </label>
            <label>
              Required document
              <input
                name="evidence"
                placeholder="Leave blank if no evidence is required"
                maxLength={120}
              />
            </label>
            <small>
              When requested, evidence must pass malware scanning and
              independent review before account creation.
            </small>
            <button className="primary" disabled={busy}>
              Create template
            </button>
          </form>
        </section>
      ) : view === "Templates" ? (
        <section>
          <h2>Department templates</h2>
          {!data.templates.length && <p>No templates yet.</p>}
          {data.templates.map((t: Row) => (
            <details key={t.id}>
              <summary>
                {t.title} · {t.department}
              </summary>
              <p>
                HR · {t.hr_task}
                <br />
                IT · {t.it_task}
                <br />
                Evidence · {t.evidence || "None"}
              </p>
              <h2>Agreement</h2>
              <p>{t.agreement}</p>
              <h2>Policy</h2>
              <p>{t.policy}</p>
            </details>
          ))}
        </section>
      ) : !chosen ? (
        <section>
          <h2>New hires</h2>
          {!candidates.length && (
            <div className="blank">
              <UserPlus />
              <p>Move an accepted offer to Onboarding in Candidates.</p>
              <button className="text" onClick={() => go("applications")}>
                Open candidates
              </button>
            </div>
          )}
          {candidates.map((r: Row) => {
            const p = data.plans.find((plan: Row) => plan.applicant === r.id);
            return (
              <div className="flowItem" key={r.id}>
                <UserPlus />
                <div>
                  <b>{r.name}</b>
                  <p>
                    {r.title} · {position(r)?.department}
                  </p>
                  {p && (
                    <small>
                      {
                        data.steps.filter(
                          (s: Row) => s.plan_id === p.id && s.completed,
                        ).length
                      }
                      /2 tasks completed ·{" "}
                      {p.acknowledged
                        ? "Terms accepted"
                        : "Awaiting acceptance"}
                    </small>
                  )}
                </div>
                <button className="text" onClick={() => tab("New hires", r)}>
                  {p ? "View plan" : "Start plan"}
                </button>
              </div>
            );
          })}
        </section>
      ) : (
        <section className="flowPanel">
          <button className="text" onClick={() => tab("New hires")}>
            <ArrowLeft />
            All new hires
          </button>
          <h2>
            {chosen.name} · {chosen.title}
          </h2>
          {!plan ? (
            <form
              className="flowStack"
              onSubmit={submit(
                "onboarding/plans",
                { applicant: chosen.id },
                "Plan assigned.",
              )}
            >
              <label>
                Checklist for {position(chosen)?.department}
                <select required name="template" defaultValue="">
                  <option value="" disabled>
                    Choose a matching template
                  </option>
                  {data.templates
                    .filter(
                      (t: Row) => t.department === position(chosen)?.department,
                    )
                    .map((t: Row) => (
                      <option key={t.id} value={t.id}>
                        {t.title}
                      </option>
                    ))}
                </select>
              </label>
              {staff("hr", "HR owner")}
              {staff("it", "IT owner")}
              {staff("buddy", "Buddy")}
              <label>
                Equipment allocation
                <input required name="equipment" maxLength={200} />
              </label>
              <label>
                Induction time (IST)
                <input name="induction" type="datetime-local" required />
              </label>
              <label>
                Probation end
                <input type="date" name="probation" required />
              </label>
              <button className="primary" disabled={busy}>
                Assign plan
              </button>
            </form>
          ) : (
            <div className="flowStack">
              <b>
                {plan.title} · {induction(plan.induction)} IST
              </b>
              <p>
                Buddy · {plan.buddy}
                <br />
                Equipment · {plan.equipment}
                <br />
                Probation ends · {plan.probation}
              </p>
              {steps.map((s: Row) => (
                <div key={s.id} className="row">
                  <b>
                    {s.team} · {s.name}
                  </b>
                  <span>{s.completed ? "Completed" : "Pending"}</span>
                </div>
              ))}
              <details>
                <summary>Employment agreement and policy</summary>
                <p>{plan.agreement}</p>
                <p>{plan.policy}</p>
              </details>
              {plan.acknowledged ? (
                <b>Terms accepted</b>
              ) : chosen.portal ? (
                <p>
                  Waiting for the candidate to acknowledge terms in the portal.
                </p>
              ) : (
                <form
                  className="flowStack"
                  onSubmit={submit(
                    "onboarding/plans/" + plan.id + "/witness",
                    {},
                    "Acceptance recorded.",
                  )}
                >
                  <label className="choice">
                    <input required type="checkbox" />I witnessed the
                    candidate’s offline acceptance of the agreement and policy.
                  </label>
                  <button className="text" disabled={busy}>
                    Record acceptance
                  </button>
                </form>
              )}
              {plan.evidence && (
                <>
                  <b>Required · {plan.evidence}</b>
                  {docs.map((doc: Row) => (
                    <p key={doc.id}>
                      {doc.title} · {doc.state}
                    </p>
                  ))}
                  {!chosen.portal && (
                    <form
                      className="flowStack"
                      onSubmit={(e) => {
                        e.preventDefault();
                        save(
                          "onboarding/" + chosen.id + "/documents",
                          new FormData(e.currentTarget),
                          "Evidence recorded.",
                        );
                      }}
                    >
                      <FileInput />
                      <button className="text" disabled={busy}>
                        Upload evidence
                      </button>
                    </form>
                  )}
                  <button className="text" onClick={() => go("documents")}>
                    Review documents
                  </button>
                </>
              )}
              {ready ? (
                <form
                  className="flowStack"
                  onSubmit={submit(
                    "employees",
                    {
                      name: chosen.name,
                      email: chosen.email,
                      application: chosen.id,
                      title: chosen.title,
                      access_role: "EMPLOYEE",
                      department: position(chosen).department,
                    },
                    "Employee created.",
                    "New hires",
                  )}
                >
                  <label>
                    Joining date
                    <input
                      type="date"
                      required
                      name="joined"
                      defaultValue={d.today}
                    />
                  </label>
                  {!shared && (
                    <label>
                      Initial password
                      <input
                        required
                        type="password"
                        name="password"
                        minLength={12}
                        autoComplete="new-password"
                      />
                    </label>
                  )}
                  <button className="primary" disabled={busy}>
                    Create employee
                  </button>
                </form>
              ) : (
                <small>
                  Complete both tasks, acknowledgement and any required evidence
                  to enable account creation.
                </small>
              )}
            </div>
          )}
        </section>
      )}
    </div>
  );
}
