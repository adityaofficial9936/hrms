import { Preboarding } from "./Joining";
import { useState, useEffect, type ReactNode, type FormEvent } from "react";
import {
  ArrowLeft,
  BriefcaseBusiness,
  CalendarClock,
  ClipboardCheck,
  KeyRound,
  Search,
} from "lucide-react";
type Row = Record<string, any>;
type Api = (path: string, body?: Row) => Promise<any>;
const date = (v: string) => new Date(v).toLocaleString();
function Test({
  test,
  act,
  busy,
  offset,
  code,
  api,
}: {
  test: Row;
  act: (action: string, test?: string, answers?: string[]) => void;
  busy: boolean;
  offset: number;
  code: string;
  api: Api;
}) {
  const [now, tick] = useState(Date.now);
  const running = test.state === "In progress";
  useEffect(() => {
    if (!running) return;
    tick(Date.now());
    const timer = setInterval(() => tick(Date.now()), 1000);
    let sent = false;
    const hidden = () => {
      if (document.hidden && !sent) {
        sent = true;
        api("careers/portal", { code, action: "focus", test: test.id }).catch(
          () => {},
        );
      }
    };
    document.addEventListener("visibilitychange", hidden);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", hidden);
    };
  }, [running, test.id]);
  const remaining = Math.ceil(
    (Date.parse(test.deadline || test.expires) -
      Math.max(now, Date.now()) -
      offset) /
      1000,
  );
  return (
    <div className="flowStack exam">
      <h2>
        {test.title} <sup>{test.state}</sup>
      </h2>
      <p>
        {test.minutes} minutes · Pass at {test.pass_percent}% · {test.penalty}{" "}
        points deducted per incorrect choice out of 100 per question
      </p>
      {test.state === "Invited" && (
        <>
          <p>
            Submit before {date(test.expires)}. One attempt. The timer continues
            if you leave. Answers are saved on submission only. Switching away
            may be logged.
          </p>
          <button
            disabled={busy}
            className="primary"
            onClick={() => act("start", test.id)}
          >
            Start assessment
          </button>
        </>
      )}
      {running &&
        (remaining > 0 ? (
          <form
            className="flowStack"
            onSubmit={(e) => {
              e.preventDefault();
              const form = new FormData(e.currentTarget);
              act(
                "submit",
                test.id,
                test.items.map((_: Row, i: number) =>
                  String(form.get(String(i)) ?? ""),
                ),
              );
            }}
          >
            <b role="timer">
              {Math.floor(remaining / 60)} min {remaining % 60} sec remaining
            </b>
            {test.items.map((q: Row, i: number) => (
              <fieldset key={i}>
                <legend>
                  {i + 1}. {q.section} · {q.kind}
                </legend>
                <p>{q.prompt}</p>
                {q.options.length ? (
                  q.options.map((option: string, n: number) => (
                    <label key={n} className="choice">
                      <input type="radio" name={String(i)} value={n} />
                      {option}
                    </label>
                  ))
                ) : (
                  <textarea
                    aria-label={"Answer " + (i + 1)}
                    rows={6}
                    maxLength={4000}
                    name={String(i)}
                  />
                )}
              </fieldset>
            ))}
            <button disabled={busy} className="primary">
              Submit answers
            </button>
          </form>
        ) : (
          <p role="alert">Time has expired. Further submissions are closed.</p>
        ))}
      {test.score != null && (
        <b>
          {test.score}% · {test.passed ? "Passed" : "Below the passing score"}
        </b>
      )}
    </div>
  );
}
export function Careers({
  jobs,
  api,
  logo,
}: {
  jobs: Row[];
  api: Api;
  logo: ReactNode;
}) {
  const [job, pick] = useState<Row>(),
    [query, find] = useState(""),
    [access, show] = useState(false),
    [submitted, confirmApplication] = useState(false),
    [copied, markCopied] = useState(false),
    [resume, setResume] = useState(""),
    [code, key] = useState(""),
    [profile, view] = useState<Row>(),
    [busy, wait] = useState(false),
    [error, fail] = useState(""),
    [offset, sync] = useState(0);
  async function run(work: () => Promise<void>) {
    if (busy) return;
    wait(true);
    fail("");
    try {
      await work();
    } catch (e: any) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  function act(action: string, test?: string, answers?: string[]) {
    run(async () => {
      const data = await api("careers/portal", {
        code: code.trim(),
        action,
        test,
        answers,
      });
      view(data);
      sync(Date.parse(data.serverTime) - Date.now());
    });
  }
  function apply(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const body = Object.fromEntries(new FormData(e.currentTarget));
    run(async () => {
      const result = await api("careers", { job: job!.id, ...body });
      key(result.code);
      confirmApplication(true);
      show(true);
      pick(undefined);
    });
  }
  const results = jobs.filter((j) =>
    [j.title, j.department, j.location]
      .join(" ")
      .toLowerCase()
      .includes(query.toLowerCase()),
  );
  const active =
    profile &&
    ["Applied", "Under Review", "Shortlisted", "Interview"].includes(
      profile.stage,
    );
  return (
    <main className="careersPage">
      <div className="row">
        {logo}
        <a href="/">Employee portal</a>
      </div>
      <section>
        {(access || job) && (
          <button
            className="text"
            onClick={() => {
              pick(undefined);
              view(undefined);
              show(false);
              key("");
              confirmApplication(false);
              markCopied(false);
              setResume("");
              fail("");
            }}
          >
            <ArrowLeft />
            All positions
          </button>
        )}
        {error && (
          <p role="alert" className="error">
            {error}
          </p>
        )}
        {profile ? (
          <>
            <div className="row">
              <h1>{profile.title}</h1>
              <sup>{profile.stage}</sup>
            </div>
            {profile.joining?.id && (
              <Preboarding
                plan={profile.joining}
                api={api}
                code={code}
                update={view}
              />
            )}
            {profile.interview && (
              <p>
                <CalendarClock /> Interview ·{" "}
                {profile.interview.replace("T", " ")} IST
              </p>
            )}
            {profile.messages.map((m: Row, i: number) => (
              <div key={i} className="flowItem">
                <div>
                  <small>{date(m.created)}</small>
                  {m.detail}
                </div>
              </div>
            ))}
            {profile.tests
              .filter((t: Row) => active || t.submitted)
              .map((t: Row) => (
                <Test
                  key={t.id}
                  test={t}
                  act={act}
                  busy={busy}
                  offset={offset}
                  api={api}
                  code={code}
                />
              ))}
            {profile.offers?.map((o: Row) => (
              <div key={o.outcome} className="flowStack">
                <h2>Offer letter</h2>
                <p>{o.terms}</p>
                <button className="text" onClick={() => window.print()}>
                  Print letter
                </button>
                {o.outcome === "Approved" && (
                  <div className="flowActions">
                    {["accept", "decline"].map((choice) => (
                      <button
                        key={choice}
                        disabled={busy}
                        className={choice === "accept" ? "primary" : "text"}
                        onClick={() => {
                          if (
                            confirm(
                              "Confirm that you want to " +
                                choice +
                                " this offer?",
                            )
                          )
                            act(choice);
                        }}
                      >
                        {choice === "accept" ? "Accept offer" : "Decline offer"}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            ))}
            <div className="flowActions">
              <button
                className="text"
                onClick={() => act("view")}
                disabled={busy}
              >
                Refresh status
              </button>
              {profile.pool_consent && (
                <button
                  className="text"
                  disabled={busy}
                  onClick={() => act("removeConsent")}
                >
                  Leave talent pool
                </button>
              )}
              {(active || profile.stage === "Selected") && (
                <button
                  disabled={busy}
                  onClick={() => {
                    if (confirm("Withdraw this application permanently?"))
                      act("withdraw");
                  }}
                >
                  Withdraw application
                </button>
              )}
            </div>
          </>
        ) : access ? (
          <form
            className="flowStack"
            onSubmit={(e) => {
              e.preventDefault();
              act("view");
            }}
          >
            <h1>{submitted ? "Application received" : "Candidate portal"}</h1>
            <p>
              Save your private code to return to this application for 90 days.
              Keep it confidential. Anyone with the code can access the
              application and respond to offers.
            </p>
            <label>
              Application code
              <input
                required
                autoComplete="off"
                value={code}
                onChange={(e) => {
                  key(e.target.value);
                  markCopied(false);
                }}
              />
            </label>
            {code && (
              <button
                type="button"
                className="text"
                onClick={() =>
                  navigator.clipboard
                    .writeText(code)
                    .then(() => markCopied(true))
                    .catch(() => fail("Select and copy the code above."))
                }
              >
                {copied ? "Code copied" : "Copy code"}
              </button>
            )}
            <button disabled={busy} className="primary">
              <KeyRound />
              View application
            </button>
          </form>
        ) : job ? (
          <form className="flowStack" onSubmit={apply}>
            <h1>{job.title}</h1>
            <p>
              {job.department} · {job.location}
            </p>
            <p>{job.description}</p>
            <label>
              Full name
              <input name="name" required maxLength={100} />
            </label>
            <label>
              Email
              <input required type="email" name="email" maxLength={150} />
            </label>
            <label>
              Import résumé text (.txt, up to 3,000 characters)
              <input
                type="file"
                accept=".txt,text/plain"
                onChange={async (e) => {
                  const file = e.currentTarget.files?.[0];
                  if (!file) return;
                  try {
                    if (
                      file.size > 12000 ||
                      !file.name.toLowerCase().endsWith(".txt")
                    )
                      throw Error();
                    const text = new TextDecoder("utf-8", {
                      fatal: true,
                    }).decode(await file.arrayBuffer());
                    if (text.length > 3000 || text.includes("\0"))
                      throw Error();
                    setResume(text);
                    fail("");
                  } catch {
                    fail(
                      "Choose a UTF-8 text résumé of up to 3,000 characters.",
                    );
                  }
                }}
              />
            </label>
            <small>
              Only the text below is sent. Omit private identifiers and banking
              details.
            </small>
            <label>
              Experience and skills
              <textarea
                name="summary"
                value={resume}
                onChange={(e) => setResume(e.target.value)}
                rows={5}
                maxLength={3000}
              />
            </label>
            <label className="choice">
              <input type="checkbox" value="true" name="pool_consent" />
              Consider me for other roles for 90 days. I can leave the talent
              pool in the portal.
            </label>
            <button disabled={busy} className="primary">
              Send application
            </button>
          </form>
        ) : (
          <>
            <div className="row">
              <h1>Open positions</h1>
              <button className="text" onClick={() => show(true)}>
                <ClipboardCheck />
                Track application
              </button>
            </div>
            <label className="jobFind">
              <Search />
              <input
                placeholder="Search roles, departments or locations"
                aria-label="Search openings"
                value={query}
                onChange={(e) => find(e.target.value)}
              />
            </label>
            {results.map((j) => (
              <div className="flowItem" key={j.id}>
                <BriefcaseBusiness />
                <div>
                  <h2>{j.title}</h2>
                  <p>
                    {j.department} · {j.location}
                  </p>
                </div>
                <button className="primary" onClick={() => pick(j)}>
                  Apply
                </button>
              </div>
            ))}
            {!results.length && <p>No matching positions.</p>}
          </>
        )}
      </section>
    </main>
  );
}
